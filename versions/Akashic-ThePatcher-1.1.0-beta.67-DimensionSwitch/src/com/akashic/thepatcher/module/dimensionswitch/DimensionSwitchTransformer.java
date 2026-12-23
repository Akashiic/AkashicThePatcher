package com.akashic.thepatcher.module.dimensionswitch;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.akashic.thepatcher.core.RuntimeSide;
import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * The edits that a change of dimension needs in other mods' classes, one per class:
 *
 *   Cinematic menu TransitionTheme: the pictures and letters of the loading screen stay loaded instead of being decoded
 *       again at every change. The screen is the same.
 *   Galacticraft JavaUtil: see TimeCommandCheck (also on a server).
 *   JourneyMap JourneymapClient: see MapSettings.
 *   FTB Chunks MapRegionData: see MapWrites.
 *   Mirai MiraiRuntimeGovernor: see DistantTerrain.
 *   Akashic Bellow DeepDataManager: see ChunkSweep.withTiles.
 *   DragonAPI ReikaTextureHelper: see ImagePixels.
 *
 * A class with another number of matches is left as it is.
 */
public final class DimensionSwitchTransformer implements IClassTransformer {

    static final String LOADING = "br.com.redeakashic.cinematic.client.TransitionTheme";
    static final String GALACTICRAFT = "micdoodle8.mods.galacticraft.core.util.JavaUtil";
    static final String JOURNEYMAP = "journeymap.client.JourneymapClient";
    static final String FTB_CHUNKS = "dev.ftb.mods.ftbchunks.client.map.MapRegionData";
    static final String MIRAI = "com.seibel.distanthorizons.core.util.threading.MiraiRuntimeGovernor";
    static final String BELLOW = "com.akashiic.bellow.storage.DeepDataManager";
    static final String DRAGON_API = "Reika.DragonAPI.Libraries.IO.ReikaTextureHelper";
    private static final String PKG = "com/akashic/thepatcher/module/dimensionswitch/";
    private static final String SECTION = "Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;";
    private static final String IMAGE = "Ljava/awt/image/BufferedImage;";
    private static final String SEMAPHORE = "Ljava/util/concurrent/Semaphore;";

    /** Every place that matches, at least one. */
    private static final int ANY = -1;
    /** Class, then how many edits it takes. */
    private static final Map<String, Integer> EDITS = new HashMap<String, Integer>();
    static {
        EDITS.put(LOADING, 1);
        EDITS.put(GALACTICRAFT, 1);
        EDITS.put(JOURNEYMAP, 1);
        EDITS.put(FTB_CHUNKS, 1);
        EDITS.put(MIRAI, 2);
        EDITS.put(BELLOW, 1);
        EDITS.put(DRAGON_API, ANY);
    }

    /** Called by StartupWaitTransformer.register. */
    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DimensionSwitch.DISABLE)) {
            BundleLog.info("Dimension switch fixes disabled by -D" + DimensionSwitch.DISABLE + "=true.");
            return;
        }
        transformers.add(DimensionSwitchTransformer.class.getName());
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        final Integer expected = bytes == null || transformedName == null ? null : EDITS.get(transformedName);
        if (expected == null || !RuntimeSide.isClient() && !GALACTICRAFT.equals(transformedName)) {
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = new Editor(writer, transformedName);
            reader.accept(editor, 0);
            if (expected == ANY ? editor.edits == 0 : editor.edits != expected) {
                BundleLog.info("Dimension switch fix not applied to " + transformedName + ": unexpected shape ("
                    + editor.edits + " places).");
                return bytes;
            }
            BundleLog.info("Dimension switch fix applied: " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Dimension switch fix rejected " + transformedName + "; original bytecode retained.", error);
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
            if (LOADING.equals(target) && "tick".equals(method)) {
                return new MethodVisitor(Opcodes.ASM5, out) {
                    @Override
                    public void visitLdcInsn(Object constant) {
                        // The time without a loading screen after which its pictures were thrown away.
                        if (Long.valueOf(1000000000L).equals(constant)) {
                            edits++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, PKG + "DimensionSwitch", "loadingScreenWait", "()J", false);
                        } else {
                            super.visitLdcInsn(constant);
                        }
                    }
                };
            }
            if (GALACTICRAFT.equals(target) && "isCalledBy".equals(method) && "(Ljava/lang/Class;)Z".equals(desc)) {
                return start(out, 1, "TimeCommandCheck", "cannotBeCaller", "(Ljava/lang/Class;)Z", true);
            }
            if (JOURNEYMAP.equals(target) && "loadConfigProperties".equals(method) && "()V".equals(desc)) {
                return start(out, 0, "MapSettings", "keep", "(Ljava/lang/Object;)Z", false);
            }
            if (FTB_CHUNKS.equals(target) && "<clinit>".equals(method)) {
                return new MethodVisitor(Opcodes.ASM5, out) {
                    @Override
                    public void visitFieldInsn(int opcode, String owner, String field, String type) {
                        if (opcode == Opcodes.PUTSTATIC && "WRITE_PERMITS".equals(field) && SEMAPHORE.equals(type)) {
                            edits++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, PKG + "MapWrites", "permits",
                                "(" + SEMAPHORE + ")" + SEMAPHORE, false);
                        }
                        super.visitFieldInsn(opcode, owner, field, type);
                    }
                };
            }
            if (DRAGON_API.equals(target)) {
                return new MethodVisitor(Opcodes.ASM5, out) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String called, String type, boolean onInterface) {
                        // The picture is the last argument, so it is on top of the stack. Leveza works inside the called method.
                        if ("Reika/DragonAPI/IO/ReikaTextureBinder".equals(owner) && "allocateAndSetupTexture".equals(called)
                            && ("(" + IMAGE + ")I").equals(type)) {
                            edits++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, PKG + "ImagePixels", "fast", "(" + IMAGE + ")" + IMAGE, false);
                        }
                        super.visitMethodInsn(opcode, owner, called, type, onInterface);
                    }
                };
            }
            if (MIRAI.equals(target) && "getEffectiveThreadLimit".equals(method) && "(I)I".equals(desc)) {
                return new MethodVisitor(Opcodes.ASM5, out) {
                    @Override
                    public void visitInsn(int opcode) {
                        if (opcode == Opcodes.IRETURN) {
                            edits++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, PKG + "DistantTerrain", "limit", "(I)I", false);
                        }
                        super.visitInsn(opcode);
                    }
                };
            }
            if (BELLOW.equals(target) && "createTileEntities".equals(method)) {
                return new MethodVisitor(Opcodes.ASM5, out) {
                    @Override
                    public void visitInsn(int opcode) {
                        super.visitInsn(opcode);
                        if (opcode == Opcodes.AALOAD) {
                            edits++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, PKG + "ChunkSweep", "withTiles",
                                "(" + SECTION + ")" + SECTION, false);
                        }
                    }
                };
            }
            return out;
        }

        /** At the start of a method: if (Helper.check(argument)) return false (or nothing). */
        private MethodVisitor start(MethodVisitor out, final int argument, final String helper, final String check,
            final String type, final boolean returnsFalse) {
            edits++;
            return new MethodVisitor(Opcodes.ASM5, out) {
                @Override
                public void visitCode() {
                    super.visitCode();
                    final Label go = new Label();
                    super.visitVarInsn(Opcodes.ALOAD, argument);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, PKG + helper, check, type, false);
                    super.visitJumpInsn(Opcodes.IFEQ, go);
                    if (returnsFalse) {
                        super.visitInsn(Opcodes.ICONST_0);
                        super.visitInsn(Opcodes.IRETURN);
                    } else {
                        super.visitInsn(Opcodes.RETURN);
                    }
                    super.visitLabel(go);
                    super.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                }
            };
        }
    }
}
