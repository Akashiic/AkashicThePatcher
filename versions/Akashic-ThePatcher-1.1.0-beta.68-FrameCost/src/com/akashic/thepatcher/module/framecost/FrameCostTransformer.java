package com.akashic.thepatcher.module.framecost;

import java.util.Arrays;
import java.util.List;

import com.akashic.thepatcher.util.BundleLog;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Work that some classes repeat for every entity, every tick or every frame, with the same result each time.
 *
 *   EventBus.post: hot events are delivered by EventLanes.
 *   AM2 PlayGround PGCommonEventHandler: asks for the contingency spell of each living entity, each tick, through a
 *       method that lists all the methods of a class. That method is now looked up once.
 *   Ars Magica 2 AMEventHandler: writes the UUID of each living entity as text, each tick, only while a "dilute time"
 *       entity exists to compare it with.
 *   Ars Magica 2 BuffStatModifiers: runs only for entities that have, or just had, an effect.
 *   Aether PlayerAether and Galacticraft TickHandlerClient: look the same field and class up at each tick and frame.
 *   Fossils and Archeology fish: the search for a mate runs only for a fish that can have one, on the server, and the
 *       spawner stops at a crowd (see FishCrowd): they are not water creatures for the game, so nothing limited them.
 *   GTNHLib VertexFormat: the integers of each Tessellator draw are copied by VertexWriters.
 *   ArchaicFix LightingEngine: asks the renderer for each section once in each run, not once for each block (LightMarks).
 *   Forge OBJ GroupObject: a part of a model is a buffer from its second draw on (see ModelPart).
 *   Witching Gadgets mirror: its frame, always the same, is one buffer (see MirrorFrame).
 *   Industrial Upgrade magnet: looks for another magnet in the lists of the chunks (see MagnetScan).
 *   Fossils: searches whose answer is thrown away, and a list that grows forever (see HerdChecks).
 *   DragonAPI TileEntityRenderEvent and EntityRenderEvent: call the renderers through Angelica again (see RendererBatches).
 *   ModelRenderer and the ModelPartBatcher of Angelica: a part keeps the scale of its first draw (RendererBatches.listScale).
 *   DragonAPI ReikaTextureHelper: its textures get names, which Angelica needs to group what uses them (see TextureNames).
 *   Dynamic Surroundings: the file of a sound is read by the sound thread (see SoundReads).
 *   JourneyMap minimap: the icons of the creatures go in few draws (see MinimapBatch).
 *   JourneyMap LoadedChunksToPoints: a chunk listed twice stopped the server (see LoadedChunks).
 *   Mekanism RenderPartTransmitter: the contents of cables and pipes are meshes drawn together (see PipeContents).
 *   DragonAPI TruncatedCube: a small cube is one draw or two, not one for each face and corner (see CubeFaces).
 *
 * A class with another number of matches is left as it is. Kill-switch: -Dakashic.frameCost.disable=true, or one of
 * them with -Dakashic.frameCost.skip=<simple class name>,...
 */
public final class FrameCostTransformer implements IClassTransformer {

    static final String DISABLE = "akashic.frameCost.disable";
    static final String SKIP = "akashic.frameCost.skip";
    static final String BUS = "cpw.mods.fml.common.eventhandler.EventBus";
    static final String PLAYGROUND = "airburn.am2playground.event.forge.PGCommonEventHandler";
    private static final String COMPAT = "airburn/am2playground/preloader/IndependentCompatibilityTransform";
    static final String ARS = "am2.AMEventHandler";
    static final String BUFFS = "am2.buffs.BuffStatModifiers";
    static final String AETHER = "com.gildedgames.the_aether.player.PlayerAether";
    static final String GALAXY = "micdoodle8.mods.galacticraft.core.tick.TickHandlerClient";
    static final String FISH = "fossilsarcheology.server.entity.EntityFishBase";
    static final String FISH_KINDS = "fossilsarcheology.server.entity.mob.Entity";
    static final String VERTICES = "com.gtnewhorizon.gtnhlib.client.renderer.vertex.VertexFormat";
    private static final String WRITERS = "com/akashic/thepatcher/module/framecost/VertexWriters";
    static final String LIGHT = "org.embeddedt.archaicfix.lighting.world.lighting.LightingEngine";
    private static final String MARKS = "com/akashic/thepatcher/module/framecost/LightMarks";
    static final String GROUP = "net.minecraftforge.client.model.obj.GroupObject";
    private static final String PART = "com/akashic/thepatcher/module/framecost/ModelPart";
    private static final String PART_FIELD = "akashic$part";
    static final String MIRROR = "witchinggadgets.client.render.TileRenderWallMirror";
    private static final String FRAME = "com/akashic/thepatcher/module/framecost/MirrorFrame";
    static final String MAGNET = "com.denfop.tiles.mechanism.TileEntityMagnet";
    private static final String SCAN = "com/akashic/thepatcher/module/framecost/MagnetScan";
    static final String DINOSAUR = "fossilsarcheology.server.entity.EntityPrehistoric";
    private static final String HERD = "com/akashic/thepatcher/module/framecost/HerdChecks";
    static final String TILE_EVENT = "Reika.DragonAPI.Instantiable.Event.Client.TileEntityRenderEvent";
    static final String ENTITY_EVENT = "Reika.DragonAPI.Instantiable.Event.Client.EntityRenderEvent";
    private static final String BATCHES = "com/akashic/thepatcher/module/framecost/RendererBatches";
    static final String TEXTURES = "Reika.DragonAPI.Libraries.IO.ReikaTextureHelper";
    private static final String NAMES = "com/akashic/thepatcher/module/framecost/TextureNames";
    static final String MODEL = "net.minecraft.client.model.ModelRenderer";
    static final String PARTS = "com.gtnewhorizons.angelica.rendering.tesr.ModelPartBatcher";
    private static final String LIST = "com/akashic/thepatcher/module/framecost/PartList";
    private static final String LIST_SCALE = "akashic$listScale";
    private static final String LIST_RENEWED = "akashic$listRenewed";
    private static final String MESHES = "Lit/unimi/dsi/fastutil/objects/Reference2ObjectOpenHashMap;";
    private static final String TILE_RENDERER = "net/minecraft/client/renderer/tileentity/TileEntitySpecialRenderer";
    private static final String RENDERER = "net/minecraft/client/renderer/entity/Render";
    static final String SOUNDS = "org.blockartistry.mod.DynSurround.client.sound.cache.SoundCache";
    private static final String READS = "com/akashic/thepatcher/module/framecost/SoundReads";
    static final String MINIMAP = "journeymap.client.ui.minimap.MiniMap";
    static final String CREATURE = "journeymap.client.render.draw.DrawEntityStep";
    private static final String BATCH = "com/akashic/thepatcher/module/framecost/MinimapBatch";
    private static final String JM_CONTEXT = "journeymap/client/render/backend/RenderContext";
    private static final String JM_LAYERS = "journeymap/client/render/backend/DrawLayers";
    private static final String JM_STEP = "journeymap/client/render/draw/DrawStep";
    static final String OUTLINE = "journeymap.common.util.LoadedChunksToPoints";
    private static final String CHUNKS = "com/akashic/thepatcher/module/framecost/LoadedChunks";
    static final String PIPES = "mekanism.client.render.RenderPartTransmitter";
    private static final String CONTENTS = "com/akashic/thepatcher/module/framecost/PipeContents";
    static final String CUBE = "Reika.DragonAPI.Instantiable.Effects.TruncatedCube";
    private static final String CUBES = "com/akashic/thepatcher/module/framecost/CubeFaces";
    private static final String LANES = "com/akashic/thepatcher/module/framecost/EventLanes";
    private static final String COSTS = "com/akashic/thepatcher/module/framecost/FrameCosts";
    private static final String CROWD = "com/akashic/thepatcher/module/framecost/FishCrowd";
    private static final String SLOWED = "slowedEntitiesUUIDs";
    private static final String LIVING_BASE = "net/minecraft/entity/EntityLivingBase";
    private static final String LIVING = "net/minecraft/entity/EntityLiving";

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Frame cost fixes disabled by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(FrameCostTransformer.class.getName());
        if (FMLLaunchHandler.side() == Side.CLIENT) ThreadPriorities.start();
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || transformedName == null) return bytes;
        final int expected = expected(transformedName);
        if (expected == 0) return bytes;
        final String simple = transformedName.substring(transformedName.lastIndexOf('.') + 1);
        if (("," + System.getProperty(SKIP, "") + ",").contains("," + simple + ",")) {
            BundleLog.info("Frame cost fix skipped by -D" + SKIP + ": " + transformedName + ".");
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = new Editor(writer, transformedName);
            reader.accept(editor, 0);
            if (editor.edits != expected && (expected > 0 || editor.edits == 0)) {
                if (expected > 0) {
                    BundleLog.info("Frame cost fix not applied to " + transformedName + ": unexpected shape ("
                        + editor.edits + " of " + expected + ").");
                }
                return bytes;
            }
            BundleLog.info("Frame cost fix applied: " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Frame cost fix rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    /** Edits a class must have; -1 when any number will do; 0 when the class is not ours. */
    private static int expected(String name) {
        switch (name) {
            case BUS: return 1;
            case PLAYGROUND: return 1;
            case ARS: return 1;
            case BUFFS: return 1;
            case AETHER: return -1;
            case GALAXY: return -1;
            case FISH: return 2;
            case VERTICES: return 1;
            case LIGHT: return 2;
            case GROUP: return 1;
            case MIRROR: return 9;
            case MAGNET: return 2;
            case SOUNDS: return 1;
            case TILE_EVENT: return 1;
            case ENTITY_EVENT: return 1;
            case TEXTURES: return 5;
            case MODEL: return 1;
            case PARTS: return 1;
            case DINOSAUR: return 3;
            case MINIMAP: return 5;
            case CREATURE: return 17;
            case OUTLINE: return 1;
            case PIPES: return 4;
            case CUBE: return 1;
            case FISH_KINDS + "Coelacanth": return -1;
            case FISH_KINDS + "Nautilus": return -1;
            case FISH_KINDS + "AlligatorGar": return -1;
            case FISH_KINDS + "Sturgeon": return -1;
            default: return 0;
        }
    }

    private static final class Editor extends ClassVisitor {
        private final String target;
        private final String internal;
        private final boolean fish;
        /** Type of the map of slowed entities, when the class has it. */
        private String slowed;
        int edits;

        Editor(ClassVisitor out, String target) {
            super(Opcodes.ASM5, out);
            this.target = target;
            internal = target.replace('.', '/');
            fish = target.startsWith("fossilsarcheology.");
        }

        @Override
        public void visit(int version, int access, String name, String signature, String parent, String[] interfaces) {
            String[] all = interfaces;
            if (MODEL.equals(target)) {
                all = interfaces == null ? new String[1] : Arrays.copyOf(interfaces, interfaces.length + 1);
                all[all.length - 1] = LIST;
            }
            super.visit(version, access, name, signature, parent, all);
        }

        @Override
        public FieldVisitor visitField(int access, String field, String desc, String signature, Object value) {
            if (SLOWED.equals(field) && (access & Opcodes.ACC_STATIC) != 0
                && ("Ljava/util/Map;".equals(desc) || "Ljava/util/HashMap;".equals(desc))) slowed = desc;
            return super.visitField(access, field, desc, signature, value);
        }

        @Override
        public void visitEnd() {
            if (GROUP.equals(target)) {
                super.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_TRANSIENT, PART_FIELD,
                    "L" + PART + ";", null, null).visitEnd();
            } else if (MODEL.equals(target)) {
                list();
            }
            super.visitEnd();
        }

        /** The fields and methods of PartList. */
        private void list() {
            final int field = Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_TRANSIENT;
            super.visitField(field, LIST_SCALE, "F", null, null).visitEnd();
            super.visitField(field, LIST_RENEWED, "Z", null, null).visitEnd();
            final MethodVisitor scale = super.visitMethod(Opcodes.ACC_PUBLIC, LIST_SCALE, "()F", null, null);
            scale.visitCode();
            scale.visitVarInsn(Opcodes.ALOAD, 0);
            scale.visitFieldInsn(Opcodes.GETFIELD, internal, LIST_SCALE, "F");
            scale.visitInsn(Opcodes.FRETURN);
            scale.visitMaxs(1, 1);
            scale.visitEnd();
            final MethodVisitor renewed = super.visitMethod(Opcodes.ACC_PUBLIC, LIST_RENEWED, "()Z", null, null);
            renewed.visitCode();
            renewed.visitVarInsn(Opcodes.ALOAD, 0);
            renewed.visitFieldInsn(Opcodes.GETFIELD, internal, LIST_RENEWED, "Z");
            renewed.visitVarInsn(Opcodes.ALOAD, 0);
            renewed.visitInsn(Opcodes.ICONST_0);
            renewed.visitFieldInsn(Opcodes.PUTFIELD, internal, LIST_RENEWED, "Z");
            renewed.visitInsn(Opcodes.IRETURN);
            renewed.visitMaxs(3, 1);
            renewed.visitEnd();
        }

        @Override
        public MethodVisitor visitMethod(int access, final String method, final String desc, String signature, String[] exceptions) {
            final MethodVisitor out = super.visitMethod(access, method, desc, signature, exceptions);
            final boolean mirror = MIRROR.equals(target) && "renderTileEntityAt".equals(method);
            return new MethodVisitor(Opcodes.ASM5, out) {
                /** 0 before the frame of the mirror, then the texture, the loop, and what comes after it. */
                private int frame;

                @Override
                public void visitCode() {
                    super.visitCode();
                    if (BUS.equals(target) && "post".equals(method)
                        && "(Lcpw/mods/fml/common/eventhandler/Event;)Z".equals(desc)) {
                        post();
                    } else if (VERTICES.equals(target) && "writeToBuffer0".equals(method) && "(J[II)J".equals(desc)) {
                        vertices();
                    } else if (LIGHT.equals(target) && "processLightUpdatesForTypeInner".equals(method)) {
                        edits++;
                        visitMethodInsn(Opcodes.INVOKESTATIC, MARKS, "begin", "()V", false);
                    } else if (MODEL.equals(target) && "func_78788_d".equals(method) && "(F)V".equals(desc)) {
                        edits++; // compileDisplayList: this.scale = scale; this.renewed = true;
                        visitVarInsn(Opcodes.ALOAD, 0);
                        visitVarInsn(Opcodes.FLOAD, 1);
                        visitFieldInsn(Opcodes.PUTFIELD, internal, LIST_SCALE, "F");
                        visitVarInsn(Opcodes.ALOAD, 0);
                        visitInsn(Opcodes.ICONST_1);
                        visitFieldInsn(Opcodes.PUTFIELD, internal, LIST_RENEWED, "Z");
                    } else if (PARTS.equals(target) && "queuePart".equals(method)
                        && desc.startsWith("(L" + MODEL.replace('.', '/') + ";F")) {
                        edits++; // scale = RendererBatches.listScale(part, scale, this.templates);
                        visitVarInsn(Opcodes.ALOAD, 1);
                        visitVarInsn(Opcodes.FLOAD, 2);
                        visitVarInsn(Opcodes.ALOAD, 0);
                        visitFieldInsn(Opcodes.GETFIELD, internal, "templates", MESHES);
                        visitMethodInsn(Opcodes.INVOKESTATIC, BATCHES, "listScale",
                            "(L" + MODEL.replace('.', '/') + ";FLjava/util/Map;)F", false);
                        visitVarInsn(Opcodes.FSTORE, 2);
                    } else if (OUTLINE.equals(target) && "recalculateChunks".equals(method)
                        && desc.startsWith("(Ljava/util/Collection;)")) {
                        edits++; // chunks = LoadedChunks.once(chunks);
                        visitVarInsn(Opcodes.ALOAD, 0);
                        visitMethodInsn(Opcodes.INVOKESTATIC, CHUNKS, "once", "(Ljava/util/Collection;)Ljava/util/Collection;", false);
                        visitVarInsn(Opcodes.ASTORE, 0);
                    } else if (PIPES.equals(target) && "renderContents".equals(method)) {
                        contents();
                    } else if (CUBE.equals(target) && "render".equals(method) && "(DDDIIZF)V".equals(desc)) {
                        edits++; // if (CubeFaces.draw(this, x, y, z, color, lines, outline, distance)) return;
                        final Label original = new Label();
                        visitVarInsn(Opcodes.ALOAD, 0);
                        visitVarInsn(Opcodes.DLOAD, 1);
                        visitVarInsn(Opcodes.DLOAD, 3);
                        visitVarInsn(Opcodes.DLOAD, 5);
                        visitVarInsn(Opcodes.ILOAD, 7);
                        visitVarInsn(Opcodes.ILOAD, 8);
                        visitVarInsn(Opcodes.ILOAD, 9);
                        visitVarInsn(Opcodes.FLOAD, 10);
                        visitMethodInsn(Opcodes.INVOKESTATIC, CUBES, "draw", "(L" + internal + ";DDDIIZF)Z", false);
                        visitJumpInsn(Opcodes.IFEQ, original);
                        visitInsn(Opcodes.RETURN);
                        visitLabel(original);
                        visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                    } else if (GROUP.equals(target) && "render".equals(method) && "()V".equals(desc)) {
                        part();
                    } else if (DINOSAUR.equals(target) && ("arePlantsNearby".equals(method) && "(I)Z".equals(desc)
                        || "isThereNearbyTypes".equals(method) && "()Z".equals(desc))) {
                        edits++;
                        final Label look = new Label();
                        visitVarInsn(Opcodes.ALOAD, 0);
                        visitFieldInsn(Opcodes.GETFIELD, internal, "field_70173_aa", "I");
                        visitMethodInsn(Opcodes.INVOKESTATIC, HERD, "due", "(I)Z", false);
                        visitJumpInsn(Opcodes.IFNE, look);
                        visitInsn(Opcodes.ICONST_0);
                        visitInsn(Opcodes.IRETURN);
                        visitLabel(look);
                        visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                    } else if (SOUNDS.equals(target) && "getBuffer".equals(method)
                        && "(Lnet/minecraft/util/ResourceLocation;)[B".equals(desc)) {
                        edits++;
                        final Label now = new Label();
                        visitVarInsn(Opcodes.ALOAD, 0);
                        visitMethodInsn(Opcodes.INVOKESTATIC, READS, "later", "(Lnet/minecraft/util/ResourceLocation;)Z", false);
                        visitJumpInsn(Opcodes.IFEQ, now);
                        visitInsn(Opcodes.ACONST_NULL);
                        visitInsn(Opcodes.ARETURN);
                        visitLabel(now);
                        visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                    } else if (BUFFS.equals(target) && "applyStatModifiersBasedOnBuffs".equals(method)
                        && ("(L" + LIVING_BASE + ";)V").equals(desc)) {
                        edits++;
                        final Label go = new Label();
                        visitVarInsn(Opcodes.ALOAD, 1);
                        visitMethodInsn(Opcodes.INVOKESTATIC, COSTS, "mayHaveBuffs", "(L" + LIVING_BASE + ";)Z", false);
                        visitJumpInsn(Opcodes.IFNE, go);
                        visitInsn(Opcodes.RETURN);
                        visitLabel(go);
                        visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                    } else if (fish && "func_70601_bi".equals(method) && "()Z".equals(desc)) {
                        edits++;
                        guard("canSpawn", Opcodes.ICONST_0, Opcodes.IRETURN);
                    } else if (FISH.equals(target) && "getClosestMate".equals(method)) {
                        edits++;
                        guard("canMate", Opcodes.ACONST_NULL, Opcodes.ARETURN);
                    }
                }

                /** if (!FishCrowd.check(this)) return value; */
                private void guard(String check, int value, int result) {
                    final Label go = new Label();
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitMethodInsn(Opcodes.INVOKESTATIC, CROWD, check, "(L" + LIVING + ";)Z", false);
                    visitJumpInsn(Opcodes.IFNE, go);
                    visitInsn(value);
                    visitInsn(result);
                    visitLabel(go);
                    visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                }

                /** if (PipeContents.cable(this, cable, at)) return; and the same for the other parts. */
                private void contents() {
                    final String end = ";Lcodechicken/lib/vec/Vector3;)V";
                    final String parts = "(Lmekanism/common/multipart/Part";
                    final String part = desc.startsWith(parts) && desc.endsWith(end)
                        ? desc.substring(parts.length(), desc.length() - end.length()) : "";
                    final String draw = "UniversalCable".equals(part) ? "cable" : "PressurizedTube".equals(part) ? "tube"
                        : "MechanicalPipe".equals(part) ? "pipe" : "ThermodynamicConductor".equals(part) ? "conductor" : null;
                    if (draw == null) return;
                    edits++;
                    final Label original = new Label();
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitVarInsn(Opcodes.ALOAD, 1);
                    visitVarInsn(Opcodes.ALOAD, 2);
                    visitMethodInsn(Opcodes.INVOKESTATIC, CONTENTS, draw,
                        "(L" + internal + ";" + desc.substring(1, desc.length() - 1) + "Z", false);
                    visitJumpInsn(Opcodes.IFEQ, original);
                    visitInsn(Opcodes.RETURN);
                    visitLabel(original);
                    visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                }

                /** if (part == null) part = new ModelPart(); if (part.draw(this)) return; */
                private void part() {
                    edits++;
                    final Label known = new Label();
                    final Label original = new Label();
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitFieldInsn(Opcodes.GETFIELD, internal, PART_FIELD, "L" + PART + ";");
                    visitJumpInsn(Opcodes.IFNONNULL, known);
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitTypeInsn(Opcodes.NEW, PART);
                    visitInsn(Opcodes.DUP);
                    visitMethodInsn(Opcodes.INVOKESPECIAL, PART, "<init>", "()V", false);
                    visitFieldInsn(Opcodes.PUTFIELD, internal, PART_FIELD, "L" + PART + ";");
                    visitLabel(known);
                    visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitFieldInsn(Opcodes.GETFIELD, internal, PART_FIELD, "L" + PART + ";");
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitMethodInsn(Opcodes.INVOKEVIRTUAL, PART, "draw", "(L" + internal + ";)Z", false);
                    visitJumpInsn(Opcodes.IFEQ, original);
                    visitInsn(Opcodes.RETURN);
                    visitLabel(original);
                    visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                }

                /** long r = VertexWriters.write(this, pointer, data, size); if (r != 0) return r; */
                private void vertices() {
                    edits++;
                    final Label original = new Label();
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitVarInsn(Opcodes.LLOAD, 1);
                    visitVarInsn(Opcodes.ALOAD, 3);
                    visitVarInsn(Opcodes.ILOAD, 4);
                    visitMethodInsn(Opcodes.INVOKESTATIC, WRITERS, "write", "(L" + internal + ";J[II)J", false);
                    visitInsn(Opcodes.DUP2);
                    visitInsn(Opcodes.LCONST_0);
                    visitInsn(Opcodes.LCMP);
                    visitJumpInsn(Opcodes.IFEQ, original);
                    visitInsn(Opcodes.LRETURN);
                    visitLabel(original);
                    visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[] { Opcodes.LONG });
                    visitInsn(Opcodes.POP2);
                }

                /** int r = EventLanes.post(this, busID, event); if (r >= 0) return r; */
                private void post() {
                    edits++;
                    final Label original = new Label();
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitFieldInsn(Opcodes.GETFIELD, internal, "busID", "I");
                    visitVarInsn(Opcodes.ALOAD, 1);
                    visitMethodInsn(Opcodes.INVOKESTATIC, LANES, "post",
                        "(L" + internal + ";ILcpw/mods/fml/common/eventhandler/Event;)I", false);
                    visitInsn(Opcodes.DUP);
                    visitJumpInsn(Opcodes.IFLT, original);
                    visitInsn(Opcodes.IRETURN);
                    visitLabel(original);
                    visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[] { Opcodes.INTEGER });
                    visitInsn(Opcodes.POP);
                }

                /** if (MagnetScan.blocked(this, TileEntityMagnet.class, time)) return; and the first search gets another time. */
                private boolean magnet(int opcode, String owner, String called, String type) {
                    final String provider = "net/minecraft/world/WorldProvider";
                    if (edits == 0 && opcode == Opcodes.INVOKESPECIAL && method.equals(called)) {
                        final Label go = new Label();
                        super.visitMethodInsn(opcode, owner, called, type, false);
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        super.visitLdcInsn(Type.getObjectType(internal));
                        super.visitVarInsn(Opcodes.ALOAD, 0);
                        super.visitFieldInsn(Opcodes.GETFIELD, internal, "field_145850_b", "Lnet/minecraft/world/World;");
                        super.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/world/World", "field_73011_w", "L" + provider + ";");
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, provider, "getWorldTime", "()J", false);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, SCAN, "blocked",
                            "(Lnet/minecraft/tileentity/TileEntity;Ljava/lang/Class;J)Z", false);
                        super.visitJumpInsn(Opcodes.IFEQ, go);
                        super.visitInsn(Opcodes.RETURN);
                        super.visitLabel(go);
                        super.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                    } else if (edits == 1 && provider.equals(owner) && "getWorldTime".equals(called)) {
                        super.visitMethodInsn(opcode, owner, called, type, false);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, SCAN, "time", "(J)J", false);
                    } else {
                        return false;
                    }
                    edits++;
                    return true;
                }

                /** Calls of the minimap that go through MinimapBatch, which gets the object as its first argument. */
                private String batched(String owner, String called) {
                    if (MINIMAP.equals(target) && "drawOnMapEntities".equals(method)) {
                        if (JM_STEP.equals(owner) && "draw".equals(called)) return "step";
                        if (!JM_CONTEXT.equals(owner)) return null;
                        return "pushPose".equals(called) ? "stepPush" : "popPose".equals(called) ? "stepPop"
                            : "translate".equals(called) ? "stepHeight" : null;
                    }
                    if (!CREATURE.equals(target) || !"drawCreature".equals(method)) return null;
                    if (JM_LAYERS.equals(owner)) return "icon".equals(called) ? "icon" : null;
                    if (!JM_CONTEXT.equals(owner)) return null;
                    return "pushPose".equals(called) ? "push" : "popPose".equals(called) ? "pop"
                        : "flushLayers".equals(called) ? "flush"
                        : "translate".equals(called) || "layer".equals(called) ? called : null;
                }

                @Override
                public void visitInsn(int opcode) {
                    if (opcode == Opcodes.RETURN && MINIMAP.equals(target) && "drawOnMapEntities".equals(method)) {
                        edits++;
                        super.visitVarInsn(Opcodes.ALOAD, 1);
                        super.visitMethodInsn(Opcodes.INVOKEINTERFACE, JM_CONTEXT, "flushLayers", "()V", true);
                    }
                    super.visitInsn(opcode);
                    if (opcode == Opcodes.ARRAYLENGTH && frame == 2) {
                        edits++;
                        frame = 3;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, FRAME, "rows", "(I)I", false);
                    }
                }

                @Override
                public void visitLdcInsn(Object value) {
                    if (mirror && frame == 0 && "witchinggadgets:textures/blocks/white.png".equals(value)) frame = 1;
                    super.visitLdcInsn(value);
                }

                /** The loop that draws the frame of the mirror. */
                private boolean mirror(String owner, String called, String type) {
                    if (frame == 1 && "bindTexture".equals(called)) {
                        frame = 2;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, owner, called, type, false);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, FRAME, "begin", "()V", false);
                    } else if (frame == 3 && "glColor3d".equals(called)) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, FRAME, "color", type, false);
                    } else if (frame == 3 && "renderPixelBlock".equals(called)) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, FRAME, "block", type, false);
                    } else if (frame == 3 && "getMirroredPlayers".equals(called)) {
                        frame = 4;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, FRAME, "end", "()V", false);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, called, type, false);
                    } else {
                        return false;
                    }
                    edits++;
                    return true;
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String called, String type, boolean isInterface) {
                    final String batched = opcode == Opcodes.INVOKEINTERFACE ? batched(owner, called) : null;
                    if (mirror && mirror(owner, called, type)) return;
                    if (MAGNET.equals(target) && "updateEntityServer".equals(method) && magnet(opcode, owner, called, type)) return;
                    if (TEXTURES.equals(target) && "glBindTexture".equals(called) && "(II)V".equals(type)) {
                        edits++;
                        super.visitInsn(Opcodes.DUP);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, NAMES, "bound", "(I)V", false);
                    }
                    if (TILE_EVENT.equals(target) && opcode == Opcodes.INVOKEVIRTUAL && TILE_RENDERER.equals(owner)
                        && "func_147500_a".equals(called)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BATCHES, "tile", "(L" + owner + ";" + type.substring(1), false);
                        return;
                    }
                    if (ENTITY_EVENT.equals(target) && opcode == Opcodes.INVOKEVIRTUAL && RENDERER.equals(owner)
                        && "func_76986_a".equals(called)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BATCHES, "entity", "(L" + owner + ";" + type.substring(1), false);
                        return;
                    }
                    if (DINOSAUR.equals(target) && "func_70636_d".equals(method) && "java/util/List".equals(owner)
                        && "add".equals(called) && "(Ljava/lang/Object;)Z".equals(type)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, HERD, "join", "(Ljava/util/List;Ljava/lang/Object;)Z", false);
                    } else if (batched != null) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BATCH, batched, "(L" + owner + ";" + type.substring(1), false);
                    } else if (LIGHT.equals(target) && "processLightUpdatesForTypeInner".equals(method)
                        && "net/minecraft/world/World".equals(owner) && "func_147479_m".equals(called) && "(III)V".equals(type)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, MARKS, "mark", "(L" + owner + ";III)V", false);
                    } else if (ARS.equals(target) && "onEntityLiving".equals(method) && "java/util/UUID".equals(owner)
                        && "toString".equals(called) && slowed != null) {
                        edits++;
                        super.visitFieldInsn(Opcodes.GETSTATIC, internal, SLOWED, slowed);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, COSTS, "key", "(Ljava/util/UUID;Ljava/util/Map;)Ljava/lang/String;", false);
                    } else if (PLAYGROUND.equals(target) && COMPAT.equals(owner) && "filterBlockedTickContingency".equals(called)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, COSTS, "tickContingency", type, false);
                    } else if (GALAXY.equals(target) && "onRenderTick".equals(method) && "java/lang/Class".equals(owner)
                        && "forName".equals(called) && "(Ljava/lang/String;)Ljava/lang/Class;".equals(type)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, COSTS, called, type, false);
                    } else if (AETHER.equals(target) && "onUpdate".equals(method) && "getPrivateValue".equals(called)
                        && "(Ljava/lang/Class;Ljava/lang/Object;[Ljava/lang/String;)Ljava/lang/Object;".equals(type)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, COSTS, called, type, false);
                    } else {
                        super.visitMethodInsn(opcode, owner, called, type, isInterface);
                    }
                }
            };
        }
    }
}
