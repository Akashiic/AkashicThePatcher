package com.akashic.thepatcher.module.framecost;

import java.util.List;

import com.akashic.thepatcher.util.BundleLog;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Angelica 2.2.57 gives the OpenGL state back in the wrong order.
 *
 * It keeps two groups of queued draws, one of model parts and one of block entity meshes, and each saves the state when it
 * starts to draw and gives it back when it ends. When a draw of a mod has to come after what is queued,
 * TranslucentPeel.flush draws the opaque part of both groups and leaves both saves open, the meshes inside the model
 * parts. Then the model parts end first and take the save of the meshes with them. The meshes still believe that they have
 * one, draw the rest without saving anything, and what they set stays: with the contents of a Mekanism cable, which are
 * drawn from behind, the whole game is inside out. Each group now closes its save when its opaque part is done and opens
 * another one for the rest.
 *
 *   ModelPartBatcher.drawOpaque and TesrBatchRenderer.drawOpaque: close the save (AngelicaBufferSource.pauseBatch).
 *   EntityRenderer.updateCameraAndRender: DrawStates.frame.
 *
 * A class with another shape is left as it is. Kill-switch: -Dakashic.drawStates.disable=true.
 */
public final class DrawStateTransformer implements IClassTransformer {

    static final String PARTS = "com.gtnewhorizons.angelica.rendering.tesr.ModelPartBatcher";
    static final String MESHES = "com.gtnewhorizons.angelica.rendering.tesr.TesrBatchRenderer";
    static final String FRAME = "net.minecraft.client.renderer.EntityRenderer";
    private static final String SOURCE = "net/coderbot/batchedentityrendering/impl/AngelicaBufferSource";
    private static final String STATES = "com/akashic/thepatcher/module/framecost/DrawStates";

    public static void register(List<String> transformers) {
        if (FMLLaunchHandler.side() != Side.CLIENT) return;
        if (Boolean.getBoolean(DrawStates.DISABLE)) {
            BundleLog.info("State of the queued draws left as it is by -D" + DrawStates.DISABLE + "=true.");
            return;
        }
        transformers.add(DrawStateTransformer.class.getName());
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !PARTS.equals(transformedName) && !MESHES.equals(transformedName) && !FRAME.equals(transformedName)) {
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = new Editor(writer, transformedName);
            reader.accept(editor, 0);
            if (editor.edits != 1) {
                BundleLog.info("State of the queued draws not corrected in " + transformedName + ": unexpected shape (" + editor.edits + ").");
                return bytes;
            }
            BundleLog.info("State of the queued draws corrected: " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("State of the queued draws: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static final class Editor extends ClassVisitor {
        private final String target;
        int edits;

        Editor(ClassVisitor out, String target) {
            super(Opcodes.ASM5, out);
            this.target = target;
        }

        @Override
        public MethodVisitor visitMethod(int access, String method, String desc, String signature, String[] exceptions) {
            final MethodVisitor out = super.visitMethod(access, method, desc, signature, exceptions);
            if (FRAME.equals(target)) {
                return "func_78480_b".equals(method) && "(F)V".equals(desc) ? new MethodVisitor(Opcodes.ASM5, out) {
                    @Override
                    public void visitCode() {
                        super.visitCode();
                        edits++;
                        visitMethodInsn(Opcodes.INVOKESTATIC, STATES, "frame", "()V", false);
                    }
                } : out;
            }
            if (!"drawOpaque".equals(method) || !"()V".equals(desc)) return out;
            return new MethodVisitor(Opcodes.ASM5, out) {
                @Override
                public void visitMethodInsn(int opcode, String owner, String name, String call, boolean itf) {
                    super.visitMethodInsn(opcode, owner, name, call, itf);
                    if (!SOURCE.equals(owner) || !"endBatchWithType".equals(name)) return;
                    edits++;
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitFieldInsn(Opcodes.GETFIELD, target.replace('.', '/'), PARTS.equals(target) ? "activeSource" : "bufferSource",
                        "L" + SOURCE + ";");
                    super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, SOURCE, "pauseBatch", "()V", false);
                }
            };
        }
    }
}
