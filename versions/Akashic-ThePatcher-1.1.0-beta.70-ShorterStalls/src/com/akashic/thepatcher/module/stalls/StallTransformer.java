package com.akashic.thepatcher.module.stalls;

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
 * Work that stops the game when something is used for the first time, or that repeats for nothing.
 *
 *   SoundSystem.CommandQueue and playing, LibraryLWJGLOpenAL.loadSound (sound library): see SoundOpens.
 *   ReikaRecipeHelper.getAllRecipesByOutput, RecipesCastingTable.getAllRecipesMaking, ItemElementCalculator: see RecipeIndex.
 *   ReflectionUtil.getFieldRecursive (IndustrialCraft 2): see FieldLookups.
 *   FullScreenOverlayRenderer.renderPylonAura (ChromatiCraft): see NearestPylons.
 *   TileEnderPillar.getNearbyTiles (Extra Utilities): see PillarScans.
 *
 * A class with another shape is left as it is. Kill-switches: -Dakashic.stalls.disable=true for all, or
 * -Dakashic.stalls.skip=SoundSystem,ReflectionUtil,... (simple class names) for some.
 */
public final class StallTransformer implements IClassTransformer {

    public static final String DISABLE = "akashic.stalls.disable", SKIP = "akashic.stalls.skip";

    static final String SOUND = "paulscode.sound.SoundSystem";
    /** The class of the game on top of it, which answers playing(name) by itself. */
    static final String STARTER = "net.minecraft.client.audio.SoundManager$SoundSystemStarterThread";
    static final String LIBRARY = "paulscode.sound.libraries.LibraryLWJGLOpenAL";
    static final String RECIPES = "Reika.DragonAPI.Libraries.ReikaRecipeHelper";
    static final String CASTING = "Reika.ChromatiCraft.Auxiliary.RecipeManagers.RecipesCastingTable";
    static final String ELEMENTS = "Reika.ChromatiCraft.Magic.ItemElementCalculator";
    static final String FIELDS = "ic2.core.util.ReflectionUtil";
    static final String OVERLAY = "Reika.ChromatiCraft.Auxiliary.Render.FullScreenOverlayRenderer";
    static final String PILLAR = "com.rwtema.extrautils.tileentity.enderconstructor.TileEnderPillar";

    private static final String HERE = "com/akashic/thepatcher/module/stalls/";
    private static final String ORIGINAL = "akashic$original";
    private static final String STACK = "Lnet/minecraft/item/ItemStack;", LIST = "Ljava/util/List;", ARRAY = "Ljava/util/ArrayList;";
    private static final String GENERATOR = "Reika/ChromatiCraft/World/IWG/PylonGenerator";
    private static final String FURNACE = "net/minecraft/item/crafting/FurnaceRecipes";
    private static final String NEAREST = "(Lnet/minecraft/world/World;DDDLReika/ChromatiCraft/Registry/CrystalElement;)L"
        + GENERATOR + "$PylonEntry;";

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Shorter stalls: off by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(StallTransformer.class.getName());
    }

    private static int expected(String type) {
        switch (type) {
            case STARTER:
            case LIBRARY:
            case RECIPES:
            case CASTING:
            case FIELDS:
            case OVERLAY:
            case PILLAR:
                return 1;
            case SOUND:
            case ELEMENTS:
                return 2;
            default:
                return 0;
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || transformedName == null) return bytes;
        final int expected = expected(transformedName);
        if (expected == 0) return bytes;
        final String simple = transformedName.substring(transformedName.lastIndexOf('.') + 1);
        if (("," + System.getProperty(SKIP, "") + ",").contains("," + simple + ",")) {
            BundleLog.info("Shorter stalls: skipped by -D" + SKIP + ": " + transformedName + ".");
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = new Editor(writer, transformedName);
            reader.accept(editor, 0);
            if (editor.edits != expected) {
                BundleLog.info("Shorter stalls: not applied to " + transformedName + ", unexpected shape (" + editor.edits + " of "
                    + expected + ").");
                return bytes;
            }
            BundleLog.info("Shorter stalls: applied to " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Shorter stalls: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static final class Editor extends ClassVisitor {
        private final String target;
        private final String type;
        private boolean frames;
        int edits;

        Editor(ClassVisitor out, String target) {
            super(Opcodes.ASM5, out);
            this.target = target;
            this.type = target.replace('.', '/');
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            // Older classes have no stack maps.
            frames = (version & 0xFFFF) >= Opcodes.V1_6;
            super.visit(version, access, name, signature, superName, interfaces);
        }

        @Override
        public MethodVisitor visitMethod(int access, String method, String desc, String signature, String[] exceptions) {
            final String id = method + desc;
            switch (target) {
                case SOUND:
                case STARTER:
                    if (id.equals("CommandQueue(Lpaulscode/sound/CommandObject;)Z") || id.equals("playing(Ljava/lang/String;)Z")) {
                        return new Head(access, method, desc, signature, exceptions);
                    }
                    break;
                case PILLAR:
                    if (id.equals("getNearbyTiles()V")) return new Head(access, method, desc, signature, exceptions);
                    break;
                case FIELDS:
                    if (id.equals("getFieldRecursive(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/reflect/Field;")) {
                        return replaced(access, method, desc, signature, exceptions, "FieldLookups", "find");
                    }
                    break;
                case RECIPES:
                    if (id.equals("getAllRecipesByOutput(" + LIST + STACK + ")" + ARRAY)) {
                        return replaced(access, method, desc, signature, exceptions, "RecipeIndex", "crafting");
                    }
                    break;
                case CASTING:
                    if (id.equals("getAllRecipesMaking(" + STACK + ")" + ARRAY)) {
                        return replaced(access, method, desc, signature, exceptions, "RecipeIndex", "casting");
                    }
                    break;
                case LIBRARY:
                    if (id.equals("loadSound(Lpaulscode/sound/FilenameURL;)Z")) return new Calls(access, method, desc, signature, exceptions);
                    break;
                case ELEMENTS:
                    if (method.equals("getFromVanillaSmelting") || method.equals("getFromThaumCraft")) {
                        return new Calls(access, method, desc, signature, exceptions);
                    }
                    break;
                default:
                    if (method.equals("renderPylonAura")) return new Calls(access, method, desc, signature, exceptions);
            }
            return super.visitMethod(access, method, desc, signature, exceptions);
        }

        /** The method becomes a call to ours, and what it was stays under another name, which ours can call. */
        private MethodVisitor replaced(int access, String method, String desc, String signature, String[] exceptions, String owner, String ours) {
            edits++;
            final MethodVisitor out = super.visitMethod(access, method, desc, signature, exceptions);
            out.visitCode();
            out.visitVarInsn(Opcodes.ALOAD, 0);
            String call = desc;
            if (CASTING.equals(target)) {
                out.visitVarInsn(Opcodes.ALOAD, 0);
                out.visitFieldInsn(Opcodes.GETFIELD, type, "recipes", "Ljava/util/HashMap;");
                call = "(L" + type + ";Ljava/util/Map;" + desc.substring(1);
            }
            out.visitVarInsn(Opcodes.ALOAD, 1);
            out.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + owner, ours, call, false);
            out.visitInsn(Opcodes.ARETURN);
            out.visitMaxs(0, 0);
            out.visitEnd();
            return super.visitMethod(access | Opcodes.ACC_SYNTHETIC, ORIGINAL, desc, null, exceptions);
        }

        private MethodVisitor plain(int access, String method, String desc, String signature, String[] exceptions) {
            return super.visitMethod(access, method, desc, signature, exceptions);
        }

        /** if (ours) return; before the rest of the method. */
        private final class Head extends MethodVisitor {
            private final boolean playing;

            Head(int access, String method, String desc, String signature, String[] exceptions) {
                super(Opcodes.ASM5, plain(access, method, desc, signature, exceptions));
                playing = method.equals("playing");
            }

            @Override
            public void visitCode() {
                super.visitCode();
                edits++;
                final Label rest = new Label();
                visitVarInsn(Opcodes.ALOAD, 0);
                if (SOUND.equals(target) || STARTER.equals(target)) {
                    visitVarInsn(Opcodes.ALOAD, 1);
                    visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "SoundOpens", playing ? "waits" : "run",
                        "(Lpaulscode/sound/SoundSystem;" + (playing ? "Ljava/lang/String;)Z" : "Lpaulscode/sound/CommandObject;)Z"), false);
                    visitJumpInsn(Opcodes.IFEQ, rest);
                    visitInsn(playing ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
                    visitInsn(Opcodes.IRETURN);
                } else {
                    visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "PillarScans", "idle", "(Lnet/minecraft/tileentity/TileEntity;)Z", false);
                    visitJumpInsn(Opcodes.IFEQ, rest);
                    // It searches as soon as it starts to work.
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitInsn(Opcodes.ICONST_0);
                    visitFieldInsn(Opcodes.PUTFIELD, type, "init", "Z");
                    visitInsn(Opcodes.RETURN);
                }
                visitLabel(rest);
                if (frames) visitFrame(Opcodes.F_SAME, 0, null, 0, null);
            }
        }

        private final class Calls extends MethodVisitor {
            private final String method;

            Calls(int access, String method, String desc, String signature, String[] exceptions) {
                super(Opcodes.ASM5, plain(access, method, desc, signature, exceptions));
                this.method = method;
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (OVERLAY.equals(target) && owner.equals(GENERATOR) && name.equals("getNearestPylonSpawn") && desc.equals(NEAREST)) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "NearestPylons", "find", "(L" + GENERATOR + ";" + desc.substring(1), false);
                    return;
                }
                if (method.equals("getFromVanillaSmelting") && owner.equals(FURNACE) && desc.equals("()Ljava/util/Map;")) {
                    then("RecipeIndex", "smelting", "(L" + FURNACE + ";" + STACK + ")Ljava/util/Map;");
                    return;
                }
                super.visitMethodInsn(opcode, owner, name, desc, itf);
                if (LIBRARY.equals(target) && owner.equals("paulscode/sound/SoundSystemConfig") && name.equals("getCodec")) {
                    then("SoundOpens", "codec", "(Lpaulscode/sound/ICodec;Lpaulscode/sound/FilenameURL;)Lpaulscode/sound/ICodec;");
                } else if (method.equals("getFromThaumCraft") && name.equals("getCraftingRecipes") && desc.equals("()" + LIST)) {
                    then("RecipeIndex", "arcane", "(" + LIST + STACK + ")" + LIST);
                }
            }

            /** What is on the stack, together with the first argument of the method, goes through ours. */
            private void then(String owner, String ours, String desc) {
                edits++;
                super.visitVarInsn(Opcodes.ALOAD, 1);
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + owner, ours, desc, false);
            }
        }
    }
}
