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
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

/**
 * Offline-only edits of two binary-only classes of the beta.55 JAR for beta.56:
 *
 *   AkashicThePatcherLoadingPlugin.getASMTransformerClass
 *       calls JourneyMapBooleanOpsTransformer.register(list) right after beta.54's
 *       ChromaShadowGuardTransformer.register(list), so it is the last entry (client and server).
 *       No branch or stack map frame is added.
 *
 *   dev.akashic.asynciconcompat.cache.StitchLayoutCache.isEnabled()
 *       gets, before its original code (which reads -Dakashic.stitchLayoutCache):
 *           if (StitchCacheJavaGuard.blocked()) return false;
 *       One branch and one F_NEW frame (empty locals and stack: the method is static with no arguments).
 *
 * Everything else in both classes is unchanged; the gates compare the rest instruction by instruction.
 *
 *   PatchBeta56 base.jar plugin-output.class stitch-output.class
 */
public final class PatchBeta56 {

    static final String PLUGIN = "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class";
    static final String STITCH = "dev/akashic/asynciconcompat/cache/StitchLayoutCache.class";
    static final String ANCHOR_OWNER = "com/akashic/thepatcher/module/chromashadow/ChromaShadowGuardTransformer";
    static final String REGISTER_OWNER = "com/akashic/thepatcher/module/java21/JourneyMapBooleanOpsTransformer";
    static final String GUARD_OWNER = "com/akashic/thepatcher/module/java21/StitchCacheJavaGuard";
    static final String REGISTER = "register";
    static final String REGISTER_DESC = "(Ljava/util/List;)V";

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException("base.jar plugin-output.class stitch-output.class");
        }
        final byte[] plugin;
        final byte[] stitch;
        try (JarFile jar = new JarFile(args[0])) {
            try (InputStream in = jar.getInputStream(jar.getJarEntry(PLUGIN))) {
                plugin = read(in);
            }
            try (InputStream in = jar.getInputStream(jar.getJarEntry(STITCH))) {
                stitch = read(in);
            }
        }
        final byte[] patchedPlugin = patchPlugin(plugin);
        final byte[] patchedStitch = patchStitch(stitch);
        write(Paths.get(args[1]), patchedPlugin);
        write(Paths.get(args[2]), patchedStitch);
        System.out.println("BETA56_PATCH PASS plugin=" + patchedPlugin.length + " stitch=" + patchedStitch.length);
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
        // ALOAD list; INVOKESTATIC ChromaShadowGuardTransformer.register(List)V  (beta.54's edit)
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

    static byte[] patchStitch(byte[] original) throws Exception {
        final ClassNode node = new ClassNode();
        new ClassReader(original).accept(node, ClassReader.EXPAND_FRAMES);
        check(node.version == 52, "unexpected StitchLayoutCache class version " + node.version);

        final MethodNode enabled = method(node, "isEnabled", "()Z");
        check((enabled.access & Opcodes.ACC_STATIC) != 0, "isEnabled is not static");
        boolean readsProperty = false;
        for (AbstractInsnNode insn = enabled.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode) {
                check(!GUARD_OWNER.equals(((MethodInsnNode) insn).owner), "already guarded");
            }
            if (insn instanceof LdcInsnNode && "akashic.stitchLayoutCache".equals(((LdcInsnNode) insn).cst)) {
                readsProperty = true;
            }
        }
        check(readsProperty, "isEnabled does not read akashic.stitchLayoutCache");

        final LabelNode original0 = new LabelNode();
        final InsnList guard = new InsnList();
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD_OWNER, "blocked", "()Z", false));
        guard.add(new JumpInsnNode(Opcodes.IFEQ, original0));
        guard.add(new InsnNode(Opcodes.ICONST_0));
        guard.add(new InsnNode(Opcodes.IRETURN));
        guard.add(original0);
        guard.add(new FrameNode(Opcodes.F_NEW, 0, new Object[0], 0, new Object[0]));
        enabled.instructions.insert(guard);
        new Analyzer<>(new BasicVerifier()).analyze(node.name, enabled);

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

    private PatchBeta56() {}
}
