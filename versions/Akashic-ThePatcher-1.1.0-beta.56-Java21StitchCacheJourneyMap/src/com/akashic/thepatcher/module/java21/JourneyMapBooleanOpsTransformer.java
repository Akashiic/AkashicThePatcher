package com.akashic.thepatcher.module.java21;

import java.util.List;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

import com.akashic.thepatcher.util.BundleLog;

/**
 * JourneyMap 6.0.2 x GTNHLib DataFixerUpper (beta.56). Client and server.
 *
 * GTNHLib 0.12 pulls DataFixerUpper-J8 10.x through FalsePatternLib. Its DynamicOps declares getBooleanValue(T)
 * abstract (it was a default method in the DFU that JourneyMap 6.0.2 was built against), and that copy wins over the one
 * inside JourneyMap. journeymap.common.nbt.Jm12NbtOps has no getBooleanValue, so the first call throws
 * AbstractMethodError in PlayerData.getPlayer during the PlayerLoggedIn handshake and the player is disconnected
 * ("Connection Lost") when joining a saved world.
 *
 * Edit: when Jm12NbtOps implements com.mojang.serialization.DynamicOps and has no getBooleanValue(Object), add
 *   public DataResult getBooleanValue(Object in) { return (DataResult) JourneyMapBooleanOps.getBooleanValue(this, in); }
 * which does what the old default did. A class that already has the method is left alone, so a fixed JourneyMap jar is
 * untouched. Fails closed (original bytes) on any surprise; ASM BasicVerifier on the added method; no branch, so no
 * stack map frame. Kill-switch -Dakashic.journeyMapBooleanOps.disable=true.
 */
public final class JourneyMapBooleanOpsTransformer implements IClassTransformer {

    static final String TARGET = "journeymap.common.nbt.Jm12NbtOps";
    static final String DYNAMIC_OPS = "com/mojang/serialization/DynamicOps";
    static final String DATA_RESULT = "com/mojang/serialization/DataResult";
    static final String NAME = "getBooleanValue";
    static final String DESC = "(Ljava/lang/Object;)L" + DATA_RESULT + ";";
    static final String HELPER = "com/akashic/thepatcher/module/java21/JourneyMapBooleanOps";
    static final String HELPER_DESC = "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
    static final String DISABLE = "akashic.journeyMapBooleanOps.disable";

    /** Called by AkashicThePatcherLoadingPlugin.getASMTransformerClass right after beta.54's ChromaShadowGuardTransformer. */
    public static void register(List<String> transformers) {
        transformers.add(JourneyMapBooleanOpsTransformer.class.getName());
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        final String target = transformedName == null ? name : transformedName;
        if (bytes == null || !TARGET.equals(target)) {
            return bytes;
        }
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("JourneyMap getBooleanValue fix disabled by -D" + DISABLE + "=true.");
            return bytes;
        }
        try {
            final ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            final String skip = patch(node);
            if (skip != null) {
                BundleLog.info("JourneyMap getBooleanValue fix not applied to " + target + ": " + skip + ".");
                return bytes;
            }
            final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            BundleLog.info("JourneyMap getBooleanValue fix applied: " + target
                + " (DataFixerUpper DynamicOps.getBooleanValue).");
            return writer.toByteArray();
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable error) {
            BundleLog.error("JourneyMap getBooleanValue fix rejected " + target + "; original bytecode retained.", error);
            return bytes;
        }
    }

    /** Adds the method; returns null when added, or why the class was left alone. */
    static String patch(ClassNode node) throws Exception {
        if (node.interfaces == null || !node.interfaces.contains(DYNAMIC_OPS)) {
            return "does not implement DynamicOps";
        }
        if ((node.access & Opcodes.ACC_INTERFACE) != 0) {
            return "is an interface";
        }
        for (MethodNode m : node.methods) {
            if (NAME.equals(m.name) && m.desc.startsWith("(") && m.desc.endsWith(")L" + DATA_RESULT + ";")) {
                return "already has getBooleanValue";
            }
        }
        final MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, NAME, DESC, null, null);
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, NAME, HELPER_DESC, false));
        method.instructions.add(new TypeInsnNode(Opcodes.CHECKCAST, DATA_RESULT));
        method.instructions.add(new InsnNode(Opcodes.ARETURN));
        method.maxLocals = 2;
        method.maxStack = 2;
        new Analyzer<>(new BasicVerifier()).analyze(node.name, method);
        node.methods.add(method);
        return null;
    }
}
