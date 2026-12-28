package com.akashic.thepatcher.module.soundguard;

import java.util.Arrays;
import java.util.List;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * CodecJOrbis (Minecraft's sound library): a sound that cannot be opened or read any more ends. The original read() asks for more until the
 * sound has ended, which it never has in those cases. The thread of the streamed sounds then turns in place with their lock, the thread of the
 * sound commands waits for that lock with the lock of all sounds, and the game waits for that one, forever.
 *
 *   readBytes: the 5 returns without more to come say that the sound has ended, if no page of it is left in memory: the file is
 *     read to its end some pages before the sound is over.
 *   initialize: also after a failure, which left it without a field that it needs, and not again at once while the sound is missing.
 *
 * SuperTiC: a tooltip for a material without an effect, which threw an exception.
 *
 * A class of another shape is left as it is. Kill-switches: -Dakashic.soundGuard.disable=true, -Dakashic.soundGuard.skip=CodecJOrbis,...
 */
public final class SoundGuardTransformer implements IClassTransformer {

    public static final String DISABLE = "akashic.soundGuard.disable";
    public static final String SKIP = "akashic.soundGuard.skip";

    static final String CODEC = "paulscode.sound.codecs.CodecJOrbis";
    static final String TOOLTIPS = "com.Zoko061602.SuperTic.TooltipEventHandler";

    private static final String OURS = "com/akashic/thepatcher/module/soundguard/Streams";
    private static final String CODEC_TYPE = "paulscode/sound/codecs/CodecJOrbis";
    private static final String STATE = "com/jcraft/jorbis/DspState";

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Sound guard: off by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(SoundGuardTransformer.class.getName());
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        final boolean codec = CODEC.equals(transformedName);
        if (bytes == null || !codec && !TOOLTIPS.equals(transformedName)) return bytes;
        if (Arrays.asList(System.getProperty(SKIP, "").split(",")).contains(transformedName.substring(transformedName.lastIndexOf('.') + 1))) {
            BundleLog.info("Sound guard: " + transformedName + " skipped.");
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = codec ? new Codec(writer) : new Tooltips(writer);
            reader.accept(editor, 0);
            if (!editor.complete()) {
                BundleLog.info("Sound guard: " + transformedName + " has another shape and stays as it is.");
                return bytes;
            }
            BundleLog.info("Sound guard: applied to " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Sound guard: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private abstract static class Editor extends ClassVisitor {
        Editor(ClassVisitor out) {
            super(Opcodes.ASM5, out);
        }

        abstract boolean complete();
    }

    private static final class Codec extends Editor {
        int version;
        int starts;
        int blocks;
        int results;
        int ends;
        int pages;

        Codec(ClassVisitor out) {
            super(out);
        }

        @Override
        boolean complete() {
            return starts == 1 && blocks == 1 && results == 6 && ends == 6 && pages == 1 && version < Opcodes.V1_6;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            this.version = version & 0xFFFF;
            super.visit(version, access, name, signature, superName, interfaces);
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
            final MethodVisitor out = super.visitMethod(access, name, desc, signature, exceptions);
            if (name.equals("initialize") && desc.equals("(Ljava/net/URL;)Z")) return new Initialize(out);
            if (name.equals("readBytes") && desc.equals("()[B")) return new ReadBytes(out);
            return out;
        }

        private final class Initialize extends MethodVisitor {
            private boolean started;

            Initialize(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitInsn(int opcode) {
                if (opcode == Opcodes.IRETURN) {
                    results++;
                    super.visitInsn(Opcodes.DUP);
                    super.visitVarInsn(Opcodes.ALOAD, 0);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, OURS, "opened", "(ZLjava/lang/Object;)V", false);
                }
                super.visitInsn(opcode);
                // After initialized(true, false), the first thing it does.
                if (opcode == Opcodes.POP && !started) {
                    started = true;
                    starts++;
                    final Label open = new Label();
                    super.visitVarInsn(Opcodes.ALOAD, 0);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, OURS, "mayOpen", "(Ljava/lang/Object;)Z", false);
                    super.visitJumpInsn(Opcodes.IFNE, open);
                    super.visitInsn(Opcodes.ICONST_0);
                    super.visitInsn(Opcodes.IRETURN);
                    super.visitLabel(open);
                }
            }

            @Override
            public void visitTypeInsn(int opcode, String type) {
                // new Block(jorbisDspState), which cleanup() had set to null.
                if (opcode == Opcodes.NEW && type.equals("com/jcraft/jorbis/Block")) {
                    blocks++;
                    super.visitVarInsn(Opcodes.ALOAD, 0);
                    super.visitTypeInsn(Opcodes.NEW, STATE);
                    super.visitInsn(Opcodes.DUP);
                    super.visitMethodInsn(Opcodes.INVOKESPECIAL, STATE, "<init>", "()V", false);
                    super.visitFieldInsn(Opcodes.PUTFIELD, CODEC_TYPE, "jorbisDspState", "L" + STATE + ";");
                }
                super.visitTypeInsn(opcode, type);
            }
        }

        private final class ReadBytes extends MethodVisitor {
            // Beyond those of the method. The class is too old for stack map frames.
            private static final int PAGE = 20;

            ReadBytes(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitCode() {
                super.visitCode();
                super.visitInsn(Opcodes.ICONST_0);
                super.visitVarInsn(Opcodes.ISTORE, PAGE);
            }

            @Override
            public void visitMethodInsn(int opcode, String type, String name, String given, boolean itf) {
                super.visitMethodInsn(opcode, type, name, given, itf);
                if (name.equals("pageout")) {
                    pages++;
                    super.visitInsn(Opcodes.DUP);
                    super.visitVarInsn(Opcodes.ISTORE, PAGE);
                }
            }

            @Override
            public void visitInsn(int opcode) {
                // Not open, ended, empty, failed to read, no more data; the sixth is the usual one.
                if (opcode == Opcodes.ARETURN && ++ends < 6) {
                    super.visitVarInsn(Opcodes.ALOAD, 0);
                    super.visitVarInsn(Opcodes.ILOAD, PAGE);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, OURS, "nothingLeft", "(I)Z", false);
                    super.visitInsn(Opcodes.ICONST_1);
                    super.visitMethodInsn(Opcodes.INVOKESPECIAL, CODEC_TYPE, "endOfStream", "(ZZ)Z", false);
                    super.visitInsn(Opcodes.POP);
                }
                super.visitInsn(opcode);
            }
        }
    }

    private static final class Tooltips extends Editor {
        int looks;

        Tooltips(ClassVisitor out) {
            super(out);
        }

        @Override
        boolean complete() {
            return looks == 14;
        }

        @Override
        public MethodVisitor visitMethod(int access, final String method, String desc, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM5, super.visitMethod(access, method, desc, signature, exceptions)) {
                @Override
                public void visitMethodInsn(int opcode, String type, String name, String given, boolean itf) {
                    if (type.equals("java/util/HashMap") && name.equals("get") && !method.equals("addGregTooltips")) {
                        looks++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, OURS, "effect",
                            "(Ljava/util/HashMap;Ljava/lang/Object;)Ljava/lang/Object;", false);
                    } else {
                        super.visitMethodInsn(opcode, type, name, given, itf);
                    }
                }
            };
        }
    }
}
