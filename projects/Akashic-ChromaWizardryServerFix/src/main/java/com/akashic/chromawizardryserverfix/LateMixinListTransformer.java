package com.akashic.chromawizardryserverfix;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

/**
 * Routes the list returned by Akashic Chromatic Expansion's AkashicLateMixins.getMixins(Set) through
 * {@link LateMixinFilter#filter(java.util.List)} (one INVOKESTATIC before each ARETURN). Nothing else changes.
 * Fails closed: an unknown shape is left as it is, with a warning.
 */
public final class LateMixinListTransformer implements IClassTransformer {

    static final String TARGET = "br.com.redeakashic.chromaabilities.mixin.AkashicLateMixins";
    static final String METHOD = "getMixins";
    static final String DESC = "(Ljava/util/Set;)Ljava/util/List;";
    static final String HOOK_OWNER = "com/akashic/chromawizardryserverfix/LateMixinFilter";
    static final String HOOK = "filter";
    static final String HOOK_DESC = "(Ljava/util/List;)Ljava/util/List;";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !TARGET.equals(transformedName == null ? name : transformedName)) {
            return bytes;
        }
        try {
            final ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            MethodNode method = null;
            for (Object o : node.methods) {
                final MethodNode m = (MethodNode) o;
                if (METHOD.equals(m.name) && DESC.equals(m.desc)) {
                    method = m;
                }
            }
            if (method == null || (method.access & Opcodes.ACC_STATIC) != 0) {
                Log.warn("AkashicLateMixins has no instance getMixins" + DESC + "; left as it is");
                return bytes;
            }
            int sites = 0;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode && HOOK_OWNER.equals(((MethodInsnNode) insn).owner)) {
                    return bytes; // already routed
                }
                if (insn.getOpcode() == Opcodes.ARETURN) {
                    final InsnList call = new InsnList();
                    call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK_OWNER, HOOK, HOOK_DESC, false));
                    method.instructions.insertBefore(insn, call);
                    sites++;
                }
            }
            if (sites == 0) {
                Log.warn("AkashicLateMixins.getMixins has no return; left as it is");
                return bytes;
            }
            new Analyzer(new BasicVerifier()).analyze(node.name, method);
            final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            Log.info("AkashicLateMixins.getMixins routed through the late mixin filter (" + sites + " return(s))");
            return writer.toByteArray();
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable error) {
            Log.error("could not patch AkashicLateMixins; left as it is", error);
            return bytes;
        }
    }
}
