package com.akashic.thepatcher.module.voice;

import java.util.List;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * AkashicVoiceChat without a microphone, see Microphones.
 *
 *   VoiceClient: the wait between two tries, and what starts it over (4 places).
 *   AutoCaptureBackend: the whole search, if it is the known one with its 2 questions.
 *
 * A version with a search of its own has another shape and is left as it is. Kill-switch: -Dakashic.voice.disable=true.
 */
public final class VoiceTransformer implements IClassTransformer {

    public static final String DISABLE = "akashic.voice.disable";

    static final String CLIENT = "dev.akashic.voicechat.client.VoiceClient";
    static final String SEARCH = "dev.akashic.voicechat.client.audio.capture.AutoCaptureBackend";

    private static final String OURS = "com/akashic/thepatcher/module/voice/Microphones";
    private static final String CAPTURE = "dev/akashic/voicechat/client/audio/capture/";
    private static final String OPEN = "(Ljava/lang/String;)L" + CAPTURE + "AudioCaptureDevice;";
    private static final Long THREE_SECONDS = 3000000000L;

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Voice: off by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(VoiceTransformer.class.getName());
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !CLIENT.equals(transformedName) && !SEARCH.equals(transformedName)) return bytes;
        final int expected = CLIENT.equals(transformedName) ? 4 : 2;
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = new Editor(writer);
            reader.accept(editor, 0);
            if (editor.edits != expected || editor.newer) {
                BundleLog.info("Voice: " + transformedName + " is of another version of the mod and stays as it is.");
                return bytes;
            }
            BundleLog.info("Voice: applied to " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Voice: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static final class Editor extends ClassVisitor {
        int edits;
        boolean newer;

        Editor(ClassVisitor out) {
            super(Opcodes.ASM5, out);
        }

        @Override
        public MethodVisitor visitMethod(int access, final String method, String desc, String signature, String[] exceptions) {
            // The names of the mod's own search.
            newer |= method.equals("superviseMicrophone") || method.equals("forgetFailures");
            if (method.equals("open") && desc.equals(OPEN)) {
                final MethodVisitor out = super.visitMethod(access, method, desc, signature, exceptions);
                out.visitCode();
                out.visitVarInsn(Opcodes.ALOAD, 1);
                out.visitMethodInsn(Opcodes.INVOKESTATIC, OURS, "search", desc, false);
                out.visitInsn(Opcodes.ARETURN);
                out.visitMaxs(0, 0);
                out.visitEnd();
                return new MethodVisitor(Opcodes.ASM5) {
                    @Override
                    public void visitMethodInsn(int opcode, String type, String name, String given, boolean itf) {
                        if (type.equals(CAPTURE + "AudioCaptureBackend") && name.equals("open") && given.equals(OPEN)) edits++;
                    }
                };
            }
            return new MethodVisitor(Opcodes.ASM5, super.visitMethod(access, method, desc, signature, exceptions)) {

                private void ours(String name, String desc) {
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, OURS, name, desc, false);
                }

                @Override
                public void visitCode() {
                    super.visitCode();
                    if (method.equals("restartMicCapture")) {
                        edits++;
                        ours("again", "()V");
                    }
                }

                @Override
                public void visitLdcInsn(Object value) {
                    if (method.equals("maintenanceLoop") && THREE_SECONDS.equals(value)) {
                        edits++;
                        ours("pause", "()J");
                    } else {
                        super.visitLdcInsn(value);
                    }
                }

                @Override
                public void visitMethodInsn(int opcode, String type, String name, String given, boolean itf) {
                    if (method.equals("startMicCapture") && type.endsWith("/MicCapture") && name.equals("start")) {
                        edits += 2;
                        ours("trying", "()V");
                        super.visitMethodInsn(opcode, type, name, given, itf);
                        ours("started", "()V");
                    } else {
                        super.visitMethodInsn(opcode, type, name, given, itf);
                    }
                }
            };
        }
    }
}
