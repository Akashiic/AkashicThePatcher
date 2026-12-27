package com.akashic.thepatcher.module.trims;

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
 * Work that mods do in each frame, or on the client thread, and whose result is not used, and a block that must not close the game.
 *
 *   WizardryClientEventHandler (Electroblob's Wizardry), RenderTickHandler (Mekanism), GirlfriendOverlayGui (OreSpawn),
 *   InfernalMobsClient (Infernal Mobs): see Aims.
 *   BiomeFogColorCalculator (Dynamic Surroundings), CachedResource (Minecraft Transit Railway): see Sweeps.
 *   RenderEventHandler (Thaumcraft): the first frame of the HUD drew the letters of a font that nothing uses.
 *   RepairRecipeHandler, RecipeHandlerQuery (Not Enough Items): see Repairs.
 *   AngelicaChunkBuilderMeshingTask (Angelica): see BrokenBlocks.
 *
 * A class with another shape is left as it is. Kill-switches: -Dakashic.trims.disable=true for all, or
 * -Dakashic.trims.skip=CachedResource,... (simple class names) for some.
 */
public final class TrimTransformer implements IClassTransformer {

    public static final String DISABLE = "akashic.trims.disable";
    public static final String SKIP = "akashic.trims.skip";

    static final String WANDS = "electroblob.wizardry.client.WizardryClientEventHandler";
    static final String MEKANISM = "mekanism.client.render.RenderTickHandler";
    static final String ORESPAWN = "mglucas0123.utils.GirlfriendOverlayGui";
    static final String INFERNAL = "atomicstryker.infernalmobs.client.InfernalMobsClient";
    static final String FOG = "org.blockartistry.mod.DynSurround.client.fog.BiomeFogColorCalculator";
    static final String RAILWAY = "org.mtr.mod.resource.CachedResource";
    static final String THAUMCRAFT = "thaumcraft.client.lib.RenderEventHandler";
    static final String REPAIRS = "codechicken.nei.recipe.RepairRecipeHandler";
    static final String RECIPES = "codechicken.nei.recipe.RecipeHandlerQuery";
    static final String TERRAIN = "com.gtnewhorizons.angelica.rendering.celeritas.AngelicaChunkBuilderMeshingTask";

    private static final String HERE = "com/akashic/thepatcher/module/trims/";
    private static final String ENTITY = "Lnet/minecraft/entity/Entity;";
    private static final String HIT = "Lnet/minecraft/util/MovingObjectPosition;";
    private static final String LIST = "Ljava/util/List;";
    private static final String BLOCK = "Lnet/minecraft/block/Block;";
    private static final String TESSELLATOR = "Lnet/minecraft/client/renderer/Tessellator;";
    private static final String BLOCKS = "Lnet/minecraft/client/renderer/RenderBlocks;";
    private static final String POOL = "Ljava/util/concurrent/ForkJoinPool;";

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Trims: off by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(TrimTransformer.class.getName());
    }

    /** How many places of the class change, 0 for the classes that are not ours; OreSpawn and Infernal Mobs: at least that. */
    private static int expected(String type) {
        switch (type) {
            case WANDS:
            case MEKANISM:
            case RAILWAY:
            case THAUMCRAFT:
            case RECIPES:
            case TERRAIN:
                return 1;
            case FOG:
            case ORESPAWN:
            case INFERNAL:
                return 2;
            case REPAIRS:
                return 6;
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
            BundleLog.info("Trims: skipped by -D" + SKIP + ": " + transformedName + ".");
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = new Editor(writer, transformedName);
            reader.accept(editor, 0);
            final boolean overlay = transformedName.equals(ORESPAWN) || transformedName.equals(INFERNAL);
            if (overlay ? editor.edits < expected : editor.edits != expected) {
                BundleLog.info("Trims: not applied to " + transformedName + ", unexpected shape (" + editor.edits + " of " + expected + ").");
                return bytes;
            }
            BundleLog.info("Trims: applied to " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Trims: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static final class Editor extends ClassVisitor {
        private final String target;
        private boolean frames;
        int edits;

        Editor(ClassVisitor out, String target) {
            super(Opcodes.ASM5, out);
            this.target = target;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            // Older classes have no stack maps.
            frames = (version & 0xFFFF) >= Opcodes.V1_6;
            super.visit(version, access, name, signature, superName, interfaces);
        }

        @Override
        public MethodVisitor visitMethod(int access, String method, String desc, String signature, String[] exceptions) {
            final MethodVisitor out = super.visitMethod(access, method, desc, signature, exceptions);
            switch (target) {
                case WANDS:
                    return method.equals("onRenderLivingEvent") ? new Call(out, "standardEntityRayTrace", "Aims", "wand",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/entity/EntityLivingBase;D)" + HIT) : out;
                case MEKANISM:
                    return method.equals("tickEnd") ? new Call(out, "func_70614_a", "Aims", "debug",
                        "(Lnet/minecraft/entity/player/EntityPlayer;DF)" + HIT) : out;
                case RAILWAY:
                    return method.equals("tick") && desc.equals("()V") ? new Call(out, "forEach", "Sweeps", "release",
                        "(Ljava/lang/Iterable;Ljava/util/function/Consumer;)V") : out;
                case ORESPAWN:
                    return method.equals("getPointedAtEntity") && desc.endsWith(")" + ENTITY) ? new Once(out, 0) : out;
                case INFERNAL:
                    return method.equals("getEntityCrosshairOver") && desc.endsWith(")" + ENTITY) ? new Once(out, 1) : out;
                case FOG:
                    return method.equals("calculate") && (access & Opcodes.ACC_SYNTHETIC) == 0 ? new Fog(out) : out;
                case THAUMCRAFT:
                    return method.equals("renderOverlay") ? new Font(out) : out;
                case TERRAIN:
                    return method.equals("drawBlock") && desc.equals("(" + BLOCK + "IIII" + TESSELLATOR + BLOCKS + ")V") ? new Terrain(out) : out;
                default:
                    return new Table(out, method);
            }
        }

        /** The calls of one name go to ours, which takes the same things from the stack. */
        private final class Call extends MethodVisitor {
            private final String theirs;
            private final String owner;
            private final String ours;
            private final String desc;

            Call(MethodVisitor out, String theirs, String owner, String ours, String desc) {
                super(Opcodes.ASM5, out);
                this.theirs = theirs;
                this.owner = owner;
                this.ours = ours;
                this.desc = desc;
            }

            @Override
            public void visitMethodInsn(int opcode, String type, String name, String given, boolean itf) {
                if (name.equals(theirs) && given.substring(given.indexOf(')')).equals(desc.substring(desc.indexOf(')')))) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + owner, ours, desc, false);
                } else {
                    super.visitMethodInsn(opcode, type, name, given, itf);
                }
            }
        }

        /** A method that finds an entity runs once per tick and overlay. */
        private final class Once extends MethodVisitor {
            private final int overlay;

            Once(MethodVisitor out, int overlay) {
                super(Opcodes.ASM5, out);
                this.overlay = overlay;
            }

            @Override
            public void visitCode() {
                super.visitCode();
                edits++;
                final Label look = new Label();
                super.visitInsn(Opcodes.ICONST_0 + overlay);
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Aims", "known", "(I)Z", false);
                super.visitJumpInsn(Opcodes.IFEQ, look);
                super.visitInsn(Opcodes.ICONST_0 + overlay);
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Aims", "last", "(I)" + ENTITY, false);
                super.visitInsn(Opcodes.ARETURN);
                super.visitLabel(look);
                if (frames) super.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
            }

            @Override
            public void visitInsn(int opcode) {
                if (opcode == Opcodes.ARETURN) {
                    edits++;
                    super.visitInsn(Opcodes.ICONST_0 + overlay);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Aims", "keep", "(" + ENTITY + "I)" + ENTITY, false);
                }
                super.visitInsn(opcode);
            }
        }

        private final class Fog extends MethodVisitor {
            private int reads;

            Fog(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            /** The first reading adds "the player moved", the second one decides. */
            @Override
            public void visitFieldInsn(int opcode, String owner, String name, String desc) {
                super.visitFieldInsn(opcode, owner, name, desc);
                if (opcode == Opcodes.GETFIELD && name.equals("doScan") && ++reads == 2) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Sweeps", "fogDue", "(Z)Z", false);
                }
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (name.equals("func_72899_e")) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Sweeps", "fogMissing", "(Lnet/minecraft/world/World;III)Z", false);
                } else {
                    super.visitMethodInsn(opcode, owner, name, desc, itf);
                }
            }
        }

        private final class Terrain extends MethodVisitor {
            Terrain(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (name.equals("func_147805_b") && desc.equals("(" + BLOCK + "III)Z")) {
                    edits++;
                    // The tessellator is the sixth parameter.
                    super.visitVarInsn(Opcodes.ALOAD, 6);
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "BrokenBlocks", "draw", "(" + BLOCKS + BLOCK + "III" + TESSELLATOR + ")Z", false);
                } else {
                    super.visitMethodInsn(opcode, owner, name, desc, itf);
                }
            }
        }

        private final class Font extends MethodVisitor {
            Font(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (name.equals("loadSystemFont") && desc.startsWith("(Ljava/lang/String;FZ)")) {
                    edits++;
                    super.visitInsn(Opcodes.POP);
                    super.visitInsn(Opcodes.POP2);
                    super.visitInsn(Opcodes.ACONST_NULL);
                } else {
                    super.visitMethodInsn(opcode, owner, name, desc, itf);
                }
            }
        }

        /** Where NEI reads its table of repairs and its pool of threads. */
        private final class Table extends MethodVisitor {
            private final String method;

            Table(MethodVisitor out, String method) {
                super(Opcodes.ASM5, out);
                this.method = method;
            }

            @Override
            public void visitCode() {
                super.visitCode();
                if (!method.equals("buildCache") || !target.equals(REPAIRS)) return;
                edits++;
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Repairs", "started", "()V", false);
            }

            @Override
            public void visitFieldInsn(int opcode, String owner, String name, String desc) {
                if (opcode == Opcodes.GETSTATIC && desc.equals(POOL) && (target.equals(RECIPES) || method.equals("buildCache"))) {
                    edits++;
                    super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Repairs", target.equals(RECIPES) ? "asked" : "ahead", "()" + POOL, false);
                    return;
                }
                super.visitFieldInsn(opcode, owner, name, desc);
                if (opcode != Opcodes.GETSTATIC || !name.equals("cachedRecipes") || !desc.equals(LIST) || method.equals("buildCache")) return;
                edits++;
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "Repairs", "orEmpty", "(" + LIST + ")" + LIST, false);
            }
        }
    }
}
