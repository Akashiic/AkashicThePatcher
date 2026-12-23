package com.akashic.thepatcher.module.steady;

import java.util.List;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Work of the game's tick in the classes of mods.
 *
 *   ParticleEngine$ParticleList.tick (DragonAPI), ParticleRenderer of Forestry, IndustrialCraft 2 and Ars Magica 2: see Sweep.
 *   RegionTexture.toRgbaBuffer (JourneyMap): see MapPictures.
 *   ShaderCache.getOrCreate (Angelica): see ShaderVariants.
 *   SimpleTexture.loadTexture (the game): the picture is read as in ImagePixels (beta.67), which DragonAPI's already were.
 *   ReikaWorldHelper.getOrCreateTemperatureNoise (DragonAPI): see WorldNoise.
 *   VersionCheckHandler (Wireless Crafting Terminal), Updater (Salis Arcana), SoulbindRequirement (CustomNPC+): see WebLookups.
 *   GridAccessException (Applied Energistics 2): "no network" is an everyday answer of its machines, given as an exception.
 *     It no longer carries the list of its callers, which is what takes the time.
 *   NetworkManagerClient.processInitPacket (IndustrialCraft 2): see PacketEnds.
 *   TileEntityScreen (RotaryCraft): see ScreenCameras.
 *   DimensionUtilities.GetBlockingAstralBarrier (Ars Magica 2): see AstralBarriers.
 *   Machines and workbenches of eight mods that go through all crafting recipes themselves: see RecipeLooks.
 *
 * A class with another shape is left as it is. Kill-switches: -Dakashic.steady.disable=true for all, or
 * -Dakashic.steady.skip=ParticleList,... (simple class names) for some.
 */
public final class SteadyTransformer implements IClassTransformer {

    public static final String SKIP = "akashic.steady.skip";

    static final String DRAGON_PARTICLES = "Reika.DragonAPI.Instantiable.Rendering.ParticleEngine$ParticleList";
    static final String FORESTRY_PARTICLES = "forestry.apiculture.render.ParticleRenderer";
    static final String IC2_PARTICLES = "ic2.core.util.ParticleRenderer";
    static final String AM2_PARTICLES = "am2.particles.ParticleRenderer";

    static final String MAP_TEXTURE = "journeymap.client.texture.RegionTexture";
    static final String SHADERS = "com.gtnewhorizons.angelica.glsm.ffp.ShaderCache";
    static final String TEXTURE = "net.minecraft.client.renderer.texture.SimpleTexture";
    static final String TERMINAL_VERSION = "net.p455w0rd.wirelesscraftingterminal.handlers.VersionCheckHandler";
    static final String SALIS_VERSION = "dev.rndmorris.salisarcana.notifications.Updater";

    static final String BOUND_ITEM = "kamkeel.npcs.controllers.data.attribute.requirement.types.SoulbindRequirement";
    static final String WORLD_HELPER = "Reika.DragonAPI.Libraries.World.ReikaWorldHelper";

    static final String NO_GRID = "appeng.me.GridAccessException";
    static final String IC2_PACKETS = "ic2.core.network.NetworkManagerClient";

    static final String CAMERA_SCREEN = "Reika.RotaryCraft.TileEntities.Auxiliary.TileEntityScreen";

    static final String BARRIERS = "am2.utility.DimensionUtilities";

    /** The class, the method with the loop, and how many recipes it asks before the loop over the whole list. */
    static final String[][] LOOPS = {
        {"cofh.lib.util.helpers.ItemHelper", "findMatchingRecipe", "0"},
        {"mekanism.common.util.MekanismUtils", "findMatchingRecipe", "0"},
        {"mekanism.common.util.RecipeUtils", "getRecipeFromGrid", "0"},
        {"blusunrize.immersiveengineering.common.util.Utils", "findRecipe", "0"},
        {"powercrystals.minefactoryreloaded.tile.machine.TileEntityLiquiCrafter", "findMatchingRecipe", "0"},
        {"com.jaquadro.minecraft.storagedrawers.block.tile.TileEntityDrawersComp", "findAllMatchingRecipes", "0"},
        {"vazkii.botania.common.block.tile.TileCraftCrate", "craft", "0"},
        {"forestry.core.recipes.RecipeUtil", "findMatchingRecipes", "1"},
        {"tconstruct.tools.inventory.CraftingStationContainer", "findMatchingRecipeCached", "1"},
    };

    private static final String IMAGE = "Ljava/awt/image/BufferedImage;";
    private static final String TRACE = "fillInStackTrace";
    private static final String RECIPE = "net/minecraft/item/crafting/IRecipe";
    private static final String HERE = "com/akashic/thepatcher/module/steady/";

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(SteadyFrames.DISABLE)) {
            BundleLog.info("Steady frames: off by -D" + SteadyFrames.DISABLE + "=true.");
            return;
        }
        transformers.add(SteadyTransformer.class.getName());
    }

    /** How many places of the class change, 0 for the classes that are not ours. */
    private static int expected(String type) {
        switch (type) {
            case DRAGON_PARTICLES:
            case FORESTRY_PARTICLES:
            case IC2_PARTICLES:
            case MAP_TEXTURE:
            case SHADERS:
            case TEXTURE:
            case SALIS_VERSION:
            case BOUND_ITEM:
            case NO_GRID:
            case BARRIERS:
                return 1;
            case TERMINAL_VERSION:
            case CAMERA_SCREEN:
                return 2;
            case WORLD_HELPER:
                return 3;
            case AM2_PARTICLES:
                return 4;
            case IC2_PACKETS:
                return 6;
            default:
                final String[] loop = loop(type);
                return loop == null ? 0 : 2 + Integer.parseInt(loop[2]);
        }
    }

    private static String[] loop(String type) {
        for (String[] loop : LOOPS) {
            if (loop[0].equals(type)) return loop;
        }
        return null;
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || transformedName == null) return bytes;
        final int expected = expected(transformedName);
        if (expected == 0) return bytes;
        final String simple = transformedName.substring(Math.max(transformedName.lastIndexOf('.'), transformedName.lastIndexOf('$')) + 1);
        if (("," + System.getProperty(SKIP, "") + ",").contains("," + simple + ",")) {
            BundleLog.info("Steady frames: skipped by -D" + SKIP + ": " + transformedName + ".");
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = new Editor(writer, transformedName);
            reader.accept(editor, 0);
            if (editor.edits != expected) {
                BundleLog.info("Steady frames: not applied to " + transformedName + ", unexpected shape (" + editor.edits + " of "
                    + expected + ").");
                return bytes;
            }
            BundleLog.info("Steady frames: applied to " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Steady frames: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static final class Editor extends ClassVisitor {
        private final String target;
        private boolean frames;
        private boolean exception;
        int edits;

        Editor(ClassVisitor out, String target) {
            super(Opcodes.ASM5, out);
            this.target = target;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            // Older classes have no stack maps.
            frames = (version & 0xFFFF) >= Opcodes.V1_6;
            exception = "java/lang/Exception".equals(superName);
            super.visit(version, access, name, signature, superName, interfaces);
        }

        @Override
        public MethodVisitor visitMethod(int access, String method, String desc, String signature, String[] exceptions) {
            final MethodVisitor out = super.visitMethod(access, method, desc, signature, exceptions);
            // One of its own already.
            if (method.equals(TRACE)) exception = false;
            switch (target) {
                case MAP_TEXTURE:
                    return desc.equals("(" + IMAGE + ")Ljava/nio/ByteBuffer;") && method.equals("toRgbaBuffer")
                        ? new Head(out, "MapPictures", "rgba", desc) : out;
                case SHADERS:
                    return method.equals("getOrCreate") ? new Shaders(out) : out;
                case TEXTURE:
                    return method.equals("func_110551_a") ? new Loads(out) : out;
                case IC2_PACKETS:
                    return method.equals("processInitPacket") ? new Ends(out) : out;
                case WORLD_HELPER:
                    return method.equals("getOrCreateTemperatureNoise") ? new Noise(out) : out;
                case TERMINAL_VERSION:
                    if (method.equals("checkVersion") && desc.endsWith(")V")) {
                        return new Head(out, "WebLookups", "waiting", "(Ljava/lang/Object;)Z");
                    }
                    return method.equals("fetchVersion") ? new Head(out, "WebLookups", "answer", "()Ljava/lang/String;") : out;
                case CAMERA_SCREEN:
                    if (method.equals("activate") && desc.endsWith(")V")) return new Head(out, "ScreenCameras", "clicked", "(Ljava/lang/Object;)V");
                    return method.equals("getCameraFromColors") && desc.equals("(Lnet/minecraft/world/World;)[I")
                        ? new Head(out, "ScreenCameras", "find", "(Ljava/lang/Object;Lnet/minecraft/world/World;)[I") : out;
                case BARRIERS:
                    return method.equals("GetBlockingAstralBarrier") && desc.startsWith("(Lnet/minecraft/world/World;III")
                        ? new Head(out, "AstralBarriers", "none", "(Lnet/minecraft/world/World;III)Z", Opcodes.ACONST_NULL, Opcodes.ARETURN) : out;
                case BOUND_ITEM:
                    return method.equals("getUsernameFromUUID")
                        ? new Head(out, "WebLookups", "owner", "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/String;") : out;
                case SALIS_VERSION:
                    return method.equals("onLogin") ? new Head(out, "WebLookups", "joined", "(Ljava/lang/Object;Ljava/lang/Object;)Z") : out;
                default:
                    final String[] recipes = loop(target);
                    if (recipes != null) return method.equals(recipes[1]) ? new Recipes(out, Integer.parseInt(recipes[2])) : out;
                    final boolean loop = desc.equals("()V") && (method.equals("tick") || method.equals("update") || method.equals("updateParticles"));
                    return loop ? new Sweeps(out) : out;
            }
        }

        private final class Sweeps extends MethodVisitor {
            Sweeps(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (name.equals("iterator") && (owner.equals("java/util/ArrayList") || owner.equals("java/util/List"))) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Sweep", "iterator", "(Ljava/util/List;)Ljava/util/Iterator;", false);
                } else {
                    super.visitMethodInsn(opcode, owner, name, desc, itf);
                }
            }
        }

        @Override
        public void visitEnd() {
            if (target.equals(NO_GRID) && exception) {
                edits++;
                final MethodVisitor trace = super.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNCHRONIZED, TRACE, "()Ljava/lang/Throwable;", null, null);
                trace.visitCode();
                trace.visitVarInsn(Opcodes.ALOAD, 0);
                trace.visitInsn(Opcodes.ARETURN);
                trace.visitMaxs(1, 1);
                trace.visitEnd();
            }
            super.visitEnd();
        }

        private final class Ends extends MethodVisitor {
            Ends(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (opcode == Opcodes.INVOKEVIRTUAL && owner.equals("java/io/DataInputStream") && (name.equals("readInt") || name.equals("readUTF"))) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "PacketEnds", name, "(L" + owner + ";" + desc.substring(1), false);
                } else {
                    super.visitMethodInsn(opcode, owner, name, desc, itf);
                }
            }
        }

        private final class Recipes extends MethodVisitor {
            private int before;

            Recipes(MethodVisitor out, int before) {
                super(Opcodes.ASM5, out);
                this.before = before;
            }

            @Override
            public void visitCode() {
                super.visitCode();
                edits++;
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "RecipeLooks", "open", "()V", false);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (opcode == Opcodes.INVOKEINTERFACE && owner.equals(RECIPE) && (name.equals("func_77569_a") || name.equals("matches"))) {
                    edits++;
                    if (before-- <= 0) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "RecipeLooks", "fits", "(L" + RECIPE + ";" + desc.substring(1), false);
                        return;
                    }
                }
                super.visitMethodInsn(opcode, owner, name, desc, itf);
            }
        }

        /**
         * At the start of a method, a call to ours with what the method was given. If ours returns true the method returns
         * (nothing, or null when it is made with the instructions for that),
         * and if it returns an object that is what the method returns. With false or null, or after a void one, the method runs as it did.
         */
        private final class Head extends MethodVisitor {
            private final String owner;
            private final String ours;
            private final String desc;
            private final int[] leave;

            Head(MethodVisitor out, String owner, String ours, String desc) {
                this(out, owner, ours, desc, Opcodes.RETURN);
            }

            Head(MethodVisitor out, String owner, String ours, String desc, int... leave) {
                super(Opcodes.ASM5, out);
                this.owner = owner;
                this.ours = ours;
                this.desc = desc;
                this.leave = leave;
            }

            @Override
            public void visitCode() {
                super.visitCode();
                edits++;
                final Label rest = new Label();
                int slot = 0;
                for (Type argument : Type.getArgumentTypes(desc)) {
                    visitVarInsn(argument.getOpcode(Opcodes.ILOAD), slot);
                    slot += argument.getSize();
                }
                visitMethodInsn(Opcodes.INVOKESTATIC, HERE + owner, ours, desc, false);
                if (desc.endsWith(")V")) return;
                if (desc.endsWith(")Z")) {
                    visitJumpInsn(Opcodes.IFEQ, rest);
                    for (int opcode : leave) visitInsn(opcode);
                    visitLabel(rest);
                    if (frames) visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                } else {
                    visitInsn(Opcodes.DUP);
                    visitJumpInsn(Opcodes.IFNULL, rest);
                    visitInsn(Opcodes.ARETURN);
                    visitLabel(rest);
                    if (frames) visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[] {Type.getReturnType(desc).getInternalName()});
                    visitInsn(Opcodes.POP);
                }
            }
        }

        private final class Shaders extends MethodVisitor {
            Shaders(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (opcode == Opcodes.INVOKESTATIC && name.equals("create") && owner.endsWith("/ffp/Program")) {
                    edits++;
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitVarInsn(Opcodes.LLOAD, 1);
                    visitVarInsn(Opcodes.ALOAD, 3);
                    visitVarInsn(Opcodes.ILOAD, 4);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "ShaderVariants", "created",
                        "(L" + SHADERS.replace('.', '/') + ";J[JI)V", false);
                }
                super.visitMethodInsn(opcode, owner, name, desc, itf);
            }
        }

        private final class Noise extends MethodVisitor {
            Noise(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            /** "x | true" becomes "x": what was put on the stack for the "|" is dropped. */
            @Override
            public void visitInsn(int opcode) {
                if (opcode == Opcodes.IOR) {
                    edits++;
                    super.visitInsn(Opcodes.POP);
                } else {
                    super.visitInsn(opcode);
                }
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (owner.equals("java/util/HashMap") && (name.equals("get") || name.equals("put"))) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "WorldNoise", name, "(Ljava/util/HashMap;" + desc.substring(1), false);
                } else {
                    super.visitMethodInsn(opcode, owner, name, desc, itf);
                }
            }
        }

        private final class Loads extends MethodVisitor {
            Loads(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                super.visitMethodInsn(opcode, owner, name, desc, itf);
                if (name.equals("read") && desc.equals("(Ljava/io/InputStream;)" + IMAGE)) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, "com/akashic/thepatcher/module/dimensionswitch/ImagePixels", "fast",
                        "(" + IMAGE + ")" + IMAGE, false);
                }
            }
        }
    }
}
