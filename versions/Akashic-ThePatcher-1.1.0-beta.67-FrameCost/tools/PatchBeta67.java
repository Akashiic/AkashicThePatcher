package com.akashic.compatlab.tools;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.jar.JarFile;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

/**
 * Offline-only edit of two binary-only classes for beta.67: getASMTransformerClass also calls
 * FrameCostTransformer.register(list), right after beta.56's JourneyMapBooleanOpsTransformer.register(list).
 * AkashicThePatcherMod.initialize also calls Profiler.install(), right after its client side check.
 * No branch or stack map frame is added; the rest of both classes is unchanged.
 *
 *   PatchBeta67 base.jar plugin-output.class mod-output.class
 */
public final class PatchBeta67 {

    static final String PLUGIN = "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class";
    static final String MOD = "com/akashic/thepatcher/AkashicThePatcherMod.class";
    static final String CONFIGS = "bootstrapDetailedConfigs";
    static final String PROFILER = "com/akashic/thepatcher/module/profiler/Profiler";
    static final String ANCHOR_OWNER = "com/akashic/thepatcher/module/java21/JourneyMapBooleanOpsTransformer";
    static final String REGISTER_OWNER = "com/akashic/thepatcher/module/framecost/FrameCostTransformer";
    static final String REGISTER = "register";
    static final String REGISTER_DESC = "(Ljava/util/List;)V";

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException("base.jar plugin-output.class mod-output.class");
        }
        final byte[] plugin;
        final byte[] mod;
        try (JarFile jar = new JarFile(args[0])) {
            try (InputStream in = jar.getInputStream(jar.getJarEntry(PLUGIN))) {
                plugin = read(in);
            }
            try (InputStream in = jar.getInputStream(jar.getJarEntry(MOD))) {
                mod = read(in);
            }
        }
        final byte[] patchedPlugin = patchPlugin(plugin);
        write(Paths.get(args[1]), patchedPlugin);
        final byte[] patchedMod = patchMod(mod);
        write(Paths.get(args[2]), patchedMod);
        System.out.println("BETA67_PATCH PASS plugin=" + patchedPlugin.length + " mod=" + patchedMod.length);
    }

    /** The first call past the client side check is bootstrapDetailedConfigs(false): the new one goes after it. */
    static byte[] patchMod(byte[] original) throws Exception {
        final ClassNode node = new ClassNode();
        new ClassReader(original).accept(node, 0);
        check(node.version == 52, "unexpected mod class version " + node.version);
        final MethodNode initialize = method(node, "initialize", "(Lcpw/mods/fml/common/event/FMLInitializationEvent;)V");
        MethodInsnNode anchor = null;
        for (AbstractInsnNode insn = initialize.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            final MethodInsnNode call = (MethodInsnNode) insn;
            check(!PROFILER.equals(call.owner), "already installs " + PROFILER);
            if (CONFIGS.equals(call.name)) {
                check(anchor == null, "client anchor found twice");
                anchor = call;
            }
        }
        check(anchor != null && anchor.getOpcode() == Opcodes.INVOKESTATIC && "(Z)V".equals(anchor.desc), "client anchor missing");
        initialize.instructions.insert(anchor, new MethodInsnNode(Opcodes.INVOKESTATIC, PROFILER, "install", "()V", false));
        new Analyzer<>(new BasicVerifier()).analyze(node.name, initialize);
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    static byte[] patchPlugin(byte[] original) throws Exception {
        final ClassNode node = new ClassNode();
        new ClassReader(original).accept(node, 0);
        check(node.version == 52, "unexpected plugin class version " + node.version);

        final MethodNode register = method(node, "getASMTransformerClass", "()[Ljava/lang/String;");
        MethodInsnNode anchor = null;
        for (AbstractInsnNode insn = register.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            final MethodInsnNode call = (MethodInsnNode) insn;
            check(!REGISTER_OWNER.equals(call.owner), "already registers " + REGISTER_OWNER);
            if (ANCHOR_OWNER.equals(call.owner) && REGISTER.equals(call.name)) {
                check(anchor == null, "anchor call found twice");
                anchor = call;
            }
        }
        check(anchor != null && anchor.getOpcode() == Opcodes.INVOKESTATIC && REGISTER_DESC.equals(anchor.desc),
            "anchor call missing");
        // ALOAD list; INVOKESTATIC JourneyMapBooleanOpsTransformer.register(List)V  (beta.56's edit)
        final AbstractInsnNode listLoad = real(anchor.getPrevious());
        check(listLoad instanceof VarInsnNode && listLoad.getOpcode() == Opcodes.ALOAD, "unexpected anchor shape");

        final InsnList call = new InsnList();
        call.add(new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) listLoad).var));
        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, REGISTER_OWNER, REGISTER, REGISTER_DESC, false));
        register.instructions.insert(anchor, call);
        new Analyzer<>(new BasicVerifier()).analyze(node.name, register);

        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    static AbstractInsnNode real(AbstractInsnNode insn) {
        while (insn != null && insn.getOpcode() < 0) insn = insn.getPrevious();
        return insn;
    }

    static MethodNode method(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) {
            if (m.name.equals(name) && m.desc.equals(desc)) return m;
        }
        throw new AssertionError("missing " + name + desc);
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static void write(Path output, byte[] data) throws IOException {
        Files.createDirectories(output.getParent());
        if (Files.exists(output)) {
            throw new FileAlreadyExistsException(output.toString());
        }
        Files.write(output, data, StandardOpenOption.CREATE_NEW);
    }

    static byte[] read(InputStream in) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) != -1;) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    private PatchBeta67() {}
}
