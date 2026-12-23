package com.akashic.thepatcher.module.threads;

import java.util.List;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Work that threads beside the game do again and again for nothing. On a laptop with four cores it takes turns from the game,
 * heats the processor, which then slows down, and leaves memory for the collector to clean.
 *
 *   MapRegion.update, MapRegionTexture (FTB Chunks): the picture of a region is redrawn when somebody looks at it, see below.
 *   JMChunkCache.put, invalidate and closeSilently (JourneyMap): see ChunkNotes.
 *   LodRequestModule, FullDataSourceRequestHandler, FullDataUpdatePropagatorV2 (Distant Horizons): see HorizonTickers.
 *   SkillTreeManager.getSkillTreeEntry (Ars Magica 2): see SkillIndex.
 *   TileEntityTeleportationPump (ChromatiCraft): see PumpSources.
 *   TextureUtil.uploadTextureImageSubImpl (the game): see below.
 *
 * FTB Chunks drew the whole picture of a region, 512 x 512 blocks, again each time a block in it changed, up to once in three seconds,
 * and sent it to the graphics card, with the map closed and its minimap turned off. Now a change only marks the picture as old. The
 * map screen and the minimap, which ask for the picture on every frame or change, have it redrawn when they do.
 *
 * The game sends a picture to the graphics card in stripes of up to 4,194,304 pixels, and made an array for a whole stripe, 16 MB, for
 * each picture, also for one of 16 x 16. An array that big takes memory regions of its own, and a few dozen new textures, as when a
 * player comes to a base, start a collection. The array now has the size of the picture, up to the same limit.
 *
 * A class with another shape is left as it is. Kill-switches: -Dakashic.quietThreads.disable=true for all, or
 * -Dakashic.quietThreads.skip=MapRegionTexture,JMChunkCache,... (simple class names) for some.
 */
public final class QuietTransformer implements IClassTransformer {

    public static final String DISABLE = "akashic.quietThreads.disable", SKIP = "akashic.quietThreads.skip";

    private static final String FTB = "dev/ftb/mods/ftbchunks/client/";
    private static final String PICTURE = FTB + "map/MapRegionTexture";
    private static final String CACHE = "journeymap/common/chunk/JMChunkCache";
    private static final String SKILLS = "am2/spell/SkillTreeManager";
    private static final String ENTRY = "am2/api/SkillTreeEntry", PART = "am2/api/spell/component/interfaces/ISkillTreeEntry";
    private static final String HORIZONS = "com/seibel/distanthorizons/core/";
    private static final String GENERATION = HORIZONS + "generation/queues/LodRequestModule";
    private static final String REQUESTS = HORIZONS + "multiplayer/server/FullDataSourceRequestHandler";
    private static final String UPDATES = HORIZONS + "file/fullDatafile/V2/FullDataUpdatePropagatorV2";

    private static final String PUMP = "Reika/ChromatiCraft/TileEntity/Acquisition/TileEntityTeleportationPump";
    private static final String FLUID_STACK = "Lnet/minecraftforge/fluids/FluidStack;";
    private static final String TEXTURES = "net/minecraft/client/renderer/texture/TextureUtil";
    private static final int STRIPE = 4194304;

    private static final String HERE = "com/akashic/thepatcher/module/threads/";
    private static final String STALE = "akashic$stale", CHANGED = "akashic$changed", SEARCH = "akashic$search", SOURCE = "akashic$source";

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Quiet threads: off by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(QuietTransformer.class.getName());
    }

    private static int expected(String type) {
        switch (type) {
            case FTB + "map/MapRegion":
            case GENERATION:
            case REQUESTS:
            case SKILLS:
            case TEXTURES:
                return 1;
            case CACHE:
            case PICTURE:
            case UPDATES:
                return 3;
            case PUMP:
                return 4;
            default:
                return 0;
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || transformedName == null) return bytes;
        final String type = transformedName.replace('.', '/');
        final int expected = expected(type);
        if (expected == 0) return bytes;
        final String simple = type.substring(type.lastIndexOf('/') + 1);
        // The two FTB classes only work together.
        final String key = simple.equals("MapRegion") ? "MapRegionTexture" : simple;
        if (("," + System.getProperty(SKIP, "") + ",").contains("," + key + ",")) {
            BundleLog.info("Quiet threads: skipped by -D" + SKIP + ": " + transformedName + ".");
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            final Editor editor = new Editor(writer, type);
            reader.accept(editor, 0);
            if (editor.edits != expected) {
                BundleLog.info("Quiet threads: not applied to " + transformedName + ", unexpected shape (" + editor.edits + " of "
                    + expected + ").");
                return bytes;
            }
            BundleLog.info("Quiet threads: applied to " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Quiet threads: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static final class Editor extends ClassVisitor {
        private final String type;
        private boolean frames;
        int edits;

        Editor(ClassVisitor out, String type) {
            super(Opcodes.ASM5, out);
            this.type = type;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            frames = (version & 0xFFFF) >= Opcodes.V1_6;
            super.visit(version, access, name, signature, superName, interfaces);
        }

        @Override
        public MethodVisitor visitMethod(int access, String method, String desc, String signature, String[] exceptions) {
            final MethodVisitor out = super.visitMethod(access, method, desc, signature, exceptions);
            final String id = method + desc;
            switch (type) {
                case PICTURE:
                    if (id.equals("requestBake()V") || method.equals("getTextureID") || method.equals("bakedTexture")) return new Head(out, method);
                    break;
                case CACHE:
                    if (id.equals("put(Ljourneymap/common/chunk/JMChunkSnapshot;)V") || id.equals("closeSilently()V")
                        || id.equals("invalidate(Lnet/minecraft/world/ChunkCoordIntPair;)V")) return new Head(out, method);
                    break;
                case SKILLS:
                    if (id.equals("getSkillTreeEntry(L" + PART + ";)L" + ENTRY + ";")) {
                        find(out);
                        return null;
                    }
                    break;
                case GENERATION:
                case REQUESTS:
                    if (id.equals("tickLoop()V")) return new Calls(out);
                    break;
                case UPDATES:
                    if (method.equals("runUpdateQueue") || method.equals("runParentUpdates") || method.equals("runChildUpdates")) return new Calls(out);
                    break;
                case PUMP:
                    if (method.equals("<init>") || method.equals("updateEntity")) return new Pump(out, method.equals("<init>"));
                    break;
                case TEXTURES:
                    if (id.equals("func_110993_a(Ljava/awt/image/BufferedImage;IIZZ)V")) return new Stripes(out);
                    break;
                default:
                    if (id.equals("update(Z)V")) return new Calls(out);
            }
            return out;
        }

        private void find(MethodVisitor out) {
            edits++;
            out.visitCode();
            out.visitVarInsn(Opcodes.ALOAD, 1);
            for (String tree : new String[] {"offenseTree", "defenseTree", "utilityTree", "talentTree"}) {
                // It asks the one instance, whatever object the method is called on.
                out.visitFieldInsn(Opcodes.GETSTATIC, SKILLS, "instance", "L" + SKILLS + ";");
                out.visitFieldInsn(Opcodes.GETFIELD, SKILLS, tree, "Ljava/util/ArrayList;");
            }
            final String list = "Ljava/util/List;";
            out.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "SkillIndex", "find", "(L" + PART + ";" + list + list + list + list + ")L" + ENTRY + ";", false);
            out.visitInsn(Opcodes.ARETURN);
            out.visitMaxs(0, 0);
            out.visitEnd();
        }

        @Override
        public void visitEnd() {
            if (type.equals(PICTURE)) {
                super.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, STALE, "Z", null, null).visitEnd();
                // On the client thread, like everything here. The minimap keeps its own cut of the picture: it looks again.
                final MethodVisitor out = super.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC, CHANGED, "()V", null, null);
                out.visitCode();
                out.visitVarInsn(Opcodes.ALOAD, 0);
                out.visitInsn(Opcodes.ICONST_1);
                out.visitFieldInsn(Opcodes.PUTFIELD, type, STALE, "Z");
                out.visitFieldInsn(Opcodes.GETSTATIC, FTB + "FTBChunksClient", "INSTANCE", "L" + FTB + "FTBChunksClient;");
                out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, FTB + "FTBChunksClient", "getMinimapRenderer", "()L" + FTB + "minimap/MinimapRenderer;", false);
                out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, FTB + "minimap/MinimapRenderer", "requestTextureRefresh", "()V", false);
                out.visitInsn(Opcodes.RETURN);
                out.visitMaxs(0, 0);
                out.visitEnd();
            }
            if (type.equals(PUMP)) {
                super.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_TRANSIENT, SEARCH, "L" + HERE + "PumpSources$Search;", null, null).visitEnd();
                // The constructor that javac made for the pump itself, with an unused last argument.
                final MethodVisitor out = super.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, SOURCE,
                    "(III" + FLUID_STACK + ")Ljava/lang/Object;", null, null);
                out.visitCode();
                out.visitTypeInsn(Opcodes.NEW, PUMP + "$FluidSource");
                out.visitInsn(Opcodes.DUP);
                for (int i = 0; i < 3; i++) out.visitVarInsn(Opcodes.ILOAD, i);
                out.visitVarInsn(Opcodes.ALOAD, 3);
                out.visitInsn(Opcodes.ACONST_NULL);
                out.visitMethodInsn(Opcodes.INVOKESPECIAL, PUMP + "$FluidSource", "<init>", "(III" + FLUID_STACK + "L" + PUMP + "$1;)V", false);
                out.visitInsn(Opcodes.ARETURN);
                out.visitMaxs(0, 0);
                out.visitEnd();
            }
            super.visitEnd();
        }

        /** Something before the rest of the method. */
        private final class Head extends MethodVisitor {
            private final String method;

            Head(MethodVisitor out, String method) {
                super(Opcodes.ASM5, out);
                this.method = method;
            }

            @Override
            public void visitCode() {
                super.visitCode();
                edits++;
                if (method.equals("closeSilently")) {
                    visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "ChunkNotes", "closed", "()V", false);
                    return;
                }
                visitVarInsn(Opcodes.ALOAD, 0);
                if (method.equals("requestBake")) {
                    visitInsn(Opcodes.ICONST_0);
                    visitFieldInsn(Opcodes.PUTFIELD, type, STALE, "Z");
                    return;
                }
                if (method.equals("invalidate")) {
                    visitVarInsn(Opcodes.ALOAD, 1);
                    visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "ChunkNotes", "dropped", "(L" + CACHE + ";Lnet/minecraft/world/ChunkCoordIntPair;)V", false);
                    return;
                }
                final Label rest = new Label();
                if (method.equals("put")) {
                    visitVarInsn(Opcodes.ALOAD, 1);
                    visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "ChunkNotes", "holds", "(L" + CACHE + ";Ljourneymap/common/chunk/JMChunkSnapshot;)Z", false);
                    visitJumpInsn(Opcodes.IFEQ, rest);
                    visitInsn(Opcodes.RETURN);
                } else {
                    visitFieldInsn(Opcodes.GETFIELD, type, STALE, "Z");
                    visitJumpInsn(Opcodes.IFEQ, rest);
                    visitVarInsn(Opcodes.ALOAD, 0);
                    visitMethodInsn(Opcodes.INVOKEVIRTUAL, type, "requestBake", "()V", false);
                }
                visitLabel(rest);
                if (frames) visitFrame(Opcodes.F_SAME, 0, null, 0, null);
            }
        }

        /**
         * The lists of the pump, and in its tick, after "int r = getRange()" of the search:
         *   search = PumpSources.step(search, fluids, counts, world, x, z, r, fastscan); scanY = PumpSources.height(search); r = -1;
         * so that the loops from -r to r have nothing to do, and the rest of the search goes on as it was.
         */
        private final class Pump extends MethodVisitor {
            private final boolean constructor;
            private boolean range;

            Pump(MethodVisitor out, boolean constructor) {
                super(Opcodes.ASM5, out);
                this.constructor = constructor;
            }

            @Override
            public void visitTypeInsn(int opcode, String name) {
                final boolean lists = constructor && opcode == Opcodes.NEW && name.equals("java/util/HashMap");
                if (lists) edits++;
                super.visitTypeInsn(opcode, lists ? HERE + "PumpSources$Lists" : name);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                range = name.equals("getRange") && desc.equals("()I");
                if (constructor && owner.equals("java/util/HashMap") && name.equals("<init>")) {
                    super.visitMethodInsn(opcode, HERE + "PumpSources$Lists", name, desc, itf);
                } else if (owner.equals("java/util/Collections") && (name.equals("shuffle") || name.equals("sort"))) {
                    edits++;
                    super.visitMethodInsn(opcode, HERE + "PumpSources", name, desc, false);
                } else {
                    super.visitMethodInsn(opcode, owner, name, desc, itf);
                }
            }

            @Override
            public void visitInsn(int opcode) {
                range = false;
                super.visitInsn(opcode);
            }

            @Override
            public void visitVarInsn(int opcode, int index) {
                super.visitVarInsn(opcode, index);
                if (!range || opcode != Opcodes.ISTORE) return;
                range = false;
                edits++;
                super.visitVarInsn(Opcodes.ALOAD, 0);
                mine(SEARCH, "L" + HERE + "PumpSources$Search;");
                mine("fluids", "Ljava/util/HashMap;");
                mine("counts", "LReika/DragonAPI/Instantiable/Data/Maps/CountMap;");
                super.visitVarInsn(Opcodes.ALOAD, 1);
                super.visitVarInsn(Opcodes.ILOAD, 2);
                super.visitVarInsn(Opcodes.ILOAD, 4);
                super.visitVarInsn(Opcodes.ILOAD, index);
                mine("fastscan", "Z");
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "PumpSources", "step", "(L" + HERE + "PumpSources$Search;Ljava/util/HashMap;"
                    + "LReika/DragonAPI/Instantiable/Data/Maps/CountMap;Lnet/minecraft/world/World;IIIZ)L" + HERE + "PumpSources$Search;", false);
                super.visitFieldInsn(Opcodes.PUTFIELD, type, SEARCH, "L" + HERE + "PumpSources$Search;");
                super.visitVarInsn(Opcodes.ALOAD, 0);
                mine(SEARCH, "L" + HERE + "PumpSources$Search;");
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "PumpSources", "height", "(L" + HERE + "PumpSources$Search;)I", false);
                super.visitFieldInsn(Opcodes.PUTFIELD, type, "scanY", "I");
                super.visitInsn(Opcodes.ICONST_M1);
                super.visitVarInsn(Opcodes.ISTORE, index);
            }

            private void mine(String field, String desc) {
                super.visitVarInsn(Opcodes.ALOAD, 0);
                super.visitFieldInsn(Opcodes.GETFIELD, type, field, desc);
            }
        }

        /** rows = 4194304 / width  becomes  rows = Math.min(4194304 / width, height) */
        private final class Stripes extends MethodVisitor {
            private boolean asked, stripe;
            private int height = -1;

            Stripes(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                super.visitMethodInsn(opcode, owner, name, desc, itf);
                asked = name.equals("getHeight") && desc.equals("()I");
            }

            @Override
            public void visitVarInsn(int opcode, int index) {
                super.visitVarInsn(opcode, index);
                if (asked && opcode == Opcodes.ISTORE) height = index;
                asked = false;
            }

            @Override
            public void visitLdcInsn(Object value) {
                super.visitLdcInsn(value);
                stripe = Integer.valueOf(STRIPE).equals(value);
            }

            @Override
            public void visitInsn(int opcode) {
                super.visitInsn(opcode);
                if (!stripe || height < 0 || opcode != Opcodes.IDIV) return;
                stripe = false;
                edits++;
                super.visitVarInsn(Opcodes.ILOAD, height);
                super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "min", "(II)I", false);
            }
        }

        private final class Calls extends MethodVisitor {
            private Object constant;

            Calls(MethodVisitor out) {
                super(Opcodes.ASM5, out);
            }

            @Override
            public void visitLdcInsn(Object value) {
                constant = value;
                super.visitLdcInsn(value);
            }

            @Override
            public void visitInvokeDynamicInsn(String name, String desc, Handle bootstrap, Object... args) {
                for (int i = 0; i < args.length; i++) {
                    if (!(args[i] instanceof Handle)) continue;
                    final Handle handle = (Handle) args[i];
                    if (!handle.getOwner().equals(PICTURE) || !handle.getName().equals("requestBake")) continue;
                    edits++;
                    args[i] = new Handle(handle.getTag(), PICTURE, CHANGED, handle.getDesc());
                }
                super.visitInvokeDynamicInsn(name, desc, bootstrap, args);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                if (owner.equals("java/lang/Thread") && name.equals("sleep") && desc.equals("(J)V")) {
                    if (type.equals(UPDATES)) {
                        ours("updates", "(J)V");
                        return;
                    }
                    if (Long.valueOf(20).equals(constant)) {
                        if (type.equals(GENERATION)) {
                            mine("lodRequestStateRef", "Ljava/util/concurrent/atomic/AtomicReference;");
                            ours("generation", "(JLjava/util/concurrent/atomic/AtomicReference;)V");
                        } else {
                            mine("pendingRequests", "Ljava/util/concurrent/ConcurrentMap;");
                            mine("requestGroupsByPos", "Ljava/util/concurrent/ConcurrentMap;");
                            ours("requests", "(JLjava/util/Map;Ljava/util/Map;)V");
                        }
                        return;
                    }
                }
                super.visitMethodInsn(opcode, owner, name, desc, itf);
                if (type.equals(UPDATES) && (name.equals("getPositionsToUpdate") || name.equals("getChildPositionsToUpdate"))) {
                    super.visitInsn(Opcodes.DUP);
                    ours("answer", "(Ljava/util/Collection;)V");
                }
            }

            private void mine(String field, String desc) {
                super.visitVarInsn(Opcodes.ALOAD, 0);
                super.visitFieldInsn(Opcodes.GETFIELD, type, field, desc);
            }

            private void ours(String name, String desc) {
                edits++;
                super.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "HorizonTickers", name, desc, false);
            }
        }
    }
}
