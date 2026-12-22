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
 * Offline-only edit of the beta.56 loading plugin for beta.57:
 *
 *   getASMTransformerClass  calls StartupWaitTransformer.register(list) right after beta.56's
 *                           JourneyMapBooleanOpsTransformer.register(list).
 *   injectData              calls StartupScanGate.arm() right after ChromaPlayerApiPreloadFix.arm().
 *
 * No branch or stack map frame is added; everything else is unchanged.
 *
 *   PatchBeta57 base.jar plugin-output.class
 */
public final class PatchBeta57 {

    static final String PLUGIN = "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class";
    static final String REGISTER_ANCHOR = "com/akashic/thepatcher/module/java21/JourneyMapBooleanOpsTransformer";
    static final String ARM_ANCHOR_SUFFIX = "ChromaPlayerApiPreloadFix";
    static final String PKG = "com/akashic/thepatcher/module/startupspeed/";
    static final String REGISTER_DESC = "(Ljava/util/List;)V";

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("base.jar plugin-output.class");
        }
        final byte[] plugin;
        try (JarFile jar = new JarFile(args[0]); InputStream in = jar.getInputStream(jar.getJarEntry(PLUGIN))) {
            plugin = read(in);
        }
        final byte[] patched = patchPlugin(plugin);
        write(Paths.get(args[1]), patched);
        System.out.println("BETA57_PATCH PASS plugin=" + patched.length);
    }

    static byte[] patchPlugin(byte[] original) throws Exception {
        final ClassNode node = new ClassNode();
        new ClassReader(original).accept(node, 0);
        check(node.version == 52, "unexpected plugin class version " + node.version);

        final MethodNode register = method(node, "getASMTransformerClass", "()[Ljava/lang/String;");
        final MethodInsnNode anchor = call(register, REGISTER_ANCHOR, "register");
        check(anchor.getOpcode() == Opcodes.INVOKESTATIC && REGISTER_DESC.equals(anchor.desc), "unexpected register call");
        final AbstractInsnNode listLoad = real(anchor.getPrevious());
        check(listLoad instanceof VarInsnNode && listLoad.getOpcode() == Opcodes.ALOAD, "unexpected anchor shape");
        final InsnList added = new InsnList();
        added.add(new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) listLoad).var));
        added.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PKG + "StartupWaitTransformer", "register", REGISTER_DESC, false));
        register.instructions.insert(anchor, added);

        final MethodNode inject = method(node, "injectData", "(Ljava/util/Map;)V");
        final MethodInsnNode arm = call(inject, ARM_ANCHOR_SUFFIX, "arm");
        check(arm.getOpcode() == Opcodes.INVOKESTATIC && "()V".equals(arm.desc), "unexpected arm call");
        inject.instructions.insert(arm,
            new MethodInsnNode(Opcodes.INVOKESTATIC, PKG + "StartupScanGate", "arm", "()V", false));

        new Analyzer<>(new BasicVerifier()).analyze(node.name, register);
        new Analyzer<>(new BasicVerifier()).analyze(node.name, inject);
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    /** The one call to owner (or a class whose name ends with it) .name in the method. */
    static MethodInsnNode call(MethodNode method, String owner, String name) {
        MethodInsnNode found = null;
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            final MethodInsnNode call = (MethodInsnNode) insn;
            check(!call.owner.startsWith(PKG), "already patched");
            if (call.owner.endsWith(owner) && name.equals(call.name)) {
                check(found == null, "anchor call found twice");
                found = call;
            }
        }
        check(found != null, "anchor call missing: " + owner);
        return found;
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

    private PatchBeta57() {}
}
