package com.akashic.thepatcher.module.startupspeed;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.akashic.thepatcher.core.RuntimeSide;
import com.akashic.thepatcher.module.dimensionswitch.DimensionSwitchTransformer;
import com.akashic.thepatcher.module.worldentry.WorldEntryTransformer;
import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

/**
 * Stops mods from holding the loading thread for small downloads and for a Scala compiler (client only).
 *
 *   ReikaFileReader.getFileAsLines(URL, int, boolean, ConnectionErrorHandler): Reika's donator lists come from
 *       StartupNet's download, already running since the core loaded; any other address goes on as before.
 *   LLibrary remote languages, Ars Magica spell name suggestions, Galacticraft and DevCapes capes, Forgotten Relics
 *       version check: the original method body moves to another name and runs on a worker thread.
 *   CustomNPC+ ScriptController: ScalaEngineStub.
 *
 * Fails closed (original bytes) when a class does not have the expected shape.
 * Kill-switch: -Dakashic.startupWait.disable=true.
 */
public final class StartupWaitTransformer implements IClassTransformer {

    static final String DISABLE = "akashic.startupWait.disable";
    static final String PKG = "com/akashic/thepatcher/module/startupspeed/";
    static final String NET = PKG + "StartupNet";
    static final String READER = "Reika.DragonAPI.IO.ReikaFileReader";
    static final String READER_DESC =
        "(Ljava/net/URL;IZLReika/DragonAPI/IO/ReikaFileReader$ConnectionErrorHandler;)Ljava/util/List;";
    static final String SCRIPTS = "noppes.npcs.controllers.ScriptController";
    static final String ORIGINAL = "akashic$original$";

    /** Class, then method name and descriptor. Only void or ignored int results. */
    static final Map<String, String[]> DEFERRED;
    static {
        final Map<String, String[]> map = new HashMap<String, String[]>();
        map.put("net.ilexiconn.llibrary.client.lang.LanguageHandler", new String[] {"load", "()V"});
        map.put("am2.network.SeventhSanctum", new String[] {"init", "()V"});
        map.put("micdoodle8.mods.galacticraft.core.proxy.ClientProxyCore", new String[] {"updateCapeList", "()V"});
        map.put("com.integral.forgottenrelics.handlers.RelicsUpdateHandler", new String[] {"init", "()V"});
        map.put("com.jadarstudios.developercapes.DevCapes", new String[] {"registerConfig", "(Ljava/net/URL;)I"});
        DEFERRED = Collections.unmodifiableMap(map);
    }

    /** Called by AkashicThePatcherLoadingPlugin.getASMTransformerClass right after beta.56's transformer. */
    public static void register(List<String> transformers) {
        WorldEntryTransformer.register(transformers);
        DimensionSwitchTransformer.register(transformers);
        if (!RuntimeSide.isClient()) {
            return;
        }
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Startup wait fixes disabled by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(StartupWaitTransformer.class.getName());
        StartupNet.prefetch();
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        final String target = transformedName == null ? name : transformedName;
        if (bytes == null || target == null) {
            return bytes;
        }
        final String[] deferred = DEFERRED.get(target);
        if (deferred == null && !READER.equals(target) && !SCRIPTS.equals(target)) {
            return bytes;
        }
        try {
            final ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            final MethodNode changed = deferred != null ? defer(node, deferred[0], deferred[1])
                : READER.equals(target) ? prefetched(node) : scala(node);
            if (changed == null) {
                BundleLog.info("Startup wait fix not applied to " + target + ": unexpected shape.");
                return bytes;
            }
            final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            final byte[] out = writer.toByteArray();
            verify(out, changed.name, changed.desc);
            BundleLog.info("Startup wait fix applied: " + target + ".");
            return out;
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable error) {
            BundleLog.error("Startup wait fix rejected " + target + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static void verify(byte[] out, String name, String desc) throws Exception {
        final ClassNode node = new ClassNode();
        new ClassReader(out).accept(node, 0);
        new Analyzer<>(new BasicVerifier()).analyze(node.name, find(node, name, desc));
    }

    private static MethodNode find(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) {
            if (name.equals(m.name) && desc.equals(m.desc)) {
                return m;
            }
        }
        return null;
    }

    /** The original body keeps running under another name, called through StartupNet.defer. */
    static MethodNode defer(ClassNode node, String name, String desc) {
        final MethodNode original = find(node, name, desc);
        if (original == null || (original.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0
            || (node.version & 0xFFFF) < Opcodes.V1_5) {
            return null;
        }
        final boolean isStatic = (original.access & Opcodes.ACC_STATIC) != 0;
        final MethodNode stub = new MethodNode(original.access & ~Opcodes.ACC_SYNCHRONIZED, name, desc, null, null);
        stub.visibleAnnotations = original.visibleAnnotations;
        original.visibleAnnotations = null;
        original.name = ORIGINAL + name;
        original.access |= Opcodes.ACC_SYNTHETIC;

        final InsnList code = stub.instructions;
        code.add(new LdcInsnNode(Type.getObjectType(node.name)));
        code.add(new LdcInsnNode(original.name));
        code.add(isStatic ? new InsnNode(Opcodes.ACONST_NULL) : new VarInsnNode(Opcodes.ALOAD, 0));
        final Type[] args = Type.getArgumentTypes(desc);
        code.add(new IntInsnNode(Opcodes.BIPUSH, args.length));
        code.add(new TypeInsnNode(Opcodes.ANEWARRAY, "java/lang/Object"));
        int local = isStatic ? 0 : 1;
        for (int i = 0; i < args.length; i++) {
            if (args[i].getSort() != Type.OBJECT) {
                return null;
            }
            code.add(new InsnNode(Opcodes.DUP));
            code.add(new IntInsnNode(Opcodes.BIPUSH, i));
            code.add(new VarInsnNode(Opcodes.ALOAD, local++));
            code.add(new InsnNode(Opcodes.AASTORE));
        }
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, NET, "defer",
            "(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;)V", false));
        if (Type.getReturnType(desc).getSort() == Type.INT) {
            code.add(new InsnNode(Opcodes.ICONST_M1));
            code.add(new InsnNode(Opcodes.IRETURN));
        } else {
            code.add(new InsnNode(Opcodes.RETURN));
        }
        node.methods.add(stub);
        return stub;
    }

    /** if (StartupNet.has(url)) return StartupNet.takeLines(url); before the original code. */
    static MethodNode prefetched(ClassNode node) {
        final MethodNode method = find(node, "getFileAsLines", READER_DESC);
        if (method == null || (method.access & Opcodes.ACC_STATIC) == 0) {
            return null;
        }
        final LabelNode original = new LabelNode();
        final InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, NET, "has", "(Ljava/net/URL;)Z", false));
        code.add(new JumpInsnNode(Opcodes.IFEQ, original));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, NET, "takeLines", "(Ljava/net/URL;)Ljava/util/List;", false));
        code.add(new InsnNode(Opcodes.ARETURN));
        code.add(original);
        code.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.insert(code);
        return method;
    }

    static MethodNode scala(ClassNode node) {
        final MethodNode init = find(node, "<init>", "()V");
        if (init == null) {
            return null;
        }
        MethodInsnNode found = null;
        for (AbstractInsnNode insn = init.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode && "getScriptEngine".equals(((MethodInsnNode) insn).name)
                && "javax/script/ScriptEngineFactory".equals(((MethodInsnNode) insn).owner)) {
                if (found != null) {
                    return null;
                }
                found = (MethodInsnNode) insn;
            }
        }
        if (found == null) {
            return null;
        }
        init.instructions.set(found, new MethodInsnNode(Opcodes.INVOKESTATIC, PKG + "ScalaEngineStub", "probe",
            "(Ljavax/script/ScriptEngineFactory;)Ljavax/script/ScriptEngine;", false));
        return init;
    }
}
