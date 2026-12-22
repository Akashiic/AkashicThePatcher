package com.akashic.thepatcher.module.mirai;

import java.util.List;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

import com.akashic.thepatcher.core.RuntimeSide;
import com.akashic.thepatcher.util.BundleLog;

/**
 * Akashic: Horizons of The Mirai leaves the fog on above the clouds (beta.64). Client only.
 *
 * Mirai's MixinEntityRenderer calls RenderHelper.enableFog() at the head of EntityRenderer.setupFog, which turns GL_FOG
 * on every time, also when Distant Horizons draws nothing. When the camera is above the clouds the last thing
 * renderWorld does is renderCloudsCheck: glDisable(GL_FOG), then setupFog(1). Vanilla only sets fog values there; with
 * Mirai the fog comes back on and stays on for the HUD, which is painted in the fog colour. In the End the clouds are at
 * y = 8, so it happens nearly everywhere there.
 *
 * Edit: enableFog() starts with
 *   if (!MixinVanillaFogCommon.cancelFog()) return;
 * the condition RenderHelper.disableFogDuringSetup() already uses at the end of the same setupFog. The enable exists to
 * undo that disable, so without one there is nothing to undo. Fails closed (original bytes) on any other shape.
 * Kill-switch -Dakashic.miraiFogLeak.disable=true.
 */
public final class MiraiFogLeakTransformer implements IClassTransformer {

    static final String TARGET = "com.seibel.distanthorizons.forge17.RenderHelper";
    static final String FOG_COMMON = "com/seibel/distanthorizons/common/commonMixins/MixinVanillaFogCommon";
    static final String DISABLE = "akashic.miraiFogLeak.disable";
    private static final int GL_FOG = 2912;

    /** Called by AkashicThePatcherLoadingPlugin.getASMTransformerClass. */
    public static void register(List<String> transformers) {
        if (RuntimeSide.isClient()) {
            transformers.add(MiraiFogLeakTransformer.class.getName());
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        final String target = transformedName == null ? name : transformedName;
        if (bytes == null || !TARGET.equals(target)) {
            return bytes;
        }
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Mirai fog leak fix disabled by -D" + DISABLE + "=true.");
            return bytes;
        }
        try {
            final ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            final String skip = patch(node);
            if (skip != null) {
                BundleLog.warn("Mirai fog leak fix not applied: " + skip + "; original bytecode retained.");
                return bytes;
            }
            final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            BundleLog.info("Mirai fog leak fix applied: the fog no longer stays on for the HUD above the clouds.");
            return writer.toByteArray();
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable error) {
            BundleLog.error("Mirai fog leak fix rejected " + target + "; original bytecode retained.", error);
            return bytes;
        }
    }

    /** Returns null when patched, or why the class was left alone. */
    static String patch(ClassNode node) throws Exception {
        final MethodNode enable = method(node, "enableFog");
        final MethodNode disable = method(node, "disableFogDuringSetup");
        if (enable == null || disable == null) {
            return "enableFog or disableFogDuringSetup is missing";
        }
        // The pair must agree on the condition: disableFogDuringSetup() starts with if (!cancelFog()) return;
        final AbstractInsnNode first = real(disable.instructions.getFirst());
        if (!cancelFog(first) || opcode(real(first.getNext())) != Opcodes.IFNE) {
            return "disableFogDuringSetup does not start with cancelFog()";
        }
        // enableFog() must be exactly LWJGL.glEnable(GL_FOG); return;
        final AbstractInsnNode service = real(enable.instructions.getFirst());
        final AbstractInsnNode fog = service == null ? null : real(service.getNext());
        final AbstractInsnNode call = fog == null ? null : real(fog.getNext());
        final AbstractInsnNode end = call == null ? null : real(call.getNext());
        if (!(service instanceof FieldInsnNode) || service.getOpcode() != Opcodes.GETSTATIC
            || !(fog instanceof IntInsnNode) || ((IntInsnNode) fog).operand != GL_FOG
            || !(call instanceof MethodInsnNode) || !"glEnable".equals(((MethodInsnNode) call).name)
            || opcode(end) != Opcodes.RETURN || real(end.getNext()) != null) {
            return "unexpected enableFog";
        }
        final LabelNode original = new LabelNode();
        final InsnList guard = new InsnList();
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, FOG_COMMON, "cancelFog", "()Z", false));
        guard.add(new JumpInsnNode(Opcodes.IFNE, original));
        guard.add(new InsnNode(Opcodes.RETURN));
        guard.add(original);
        guard.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        enable.instructions.insert(guard);
        new Analyzer<>(new BasicVerifier()).analyze(node.name, enable);
        return null;
    }

    private static MethodNode method(ClassNode node, String name) {
        for (MethodNode m : node.methods) {
            if (name.equals(m.name) && "()V".equals(m.desc) && (m.access & Opcodes.ACC_STATIC) != 0) {
                return m;
            }
        }
        return null;
    }

    private static boolean cancelFog(AbstractInsnNode insn) {
        return insn instanceof MethodInsnNode && insn.getOpcode() == Opcodes.INVOKESTATIC
            && FOG_COMMON.equals(((MethodInsnNode) insn).owner) && "cancelFog".equals(((MethodInsnNode) insn).name)
            && "()Z".equals(((MethodInsnNode) insn).desc);
    }

    private static int opcode(AbstractInsnNode insn) {
        return insn == null ? -1 : insn.getOpcode();
    }

    /** The instruction itself or the next one that is not a label, line or frame. */
    private static AbstractInsnNode real(AbstractInsnNode insn) {
        while (insn != null && insn.getOpcode() < 0) insn = insn.getNext();
        return insn;
    }
}
