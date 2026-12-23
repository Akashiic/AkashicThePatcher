package com.akashic.thepatcher.module.dimensionswitch;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.falsepattern.endlessids.mixin.helpers.SubChunkBlockHook;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * The passes over every block that a client makes when a chunk arrives, with the same results as the originals.
 *
 * For each 16x16x16 section the game counts its blocks, and Angelica (and Akashic Bellow, below Y 0) looks for tile
 * entities to create; for each column it looks for the highest block that stops light. All of them asked for one block
 * at a time through several calls. Here the ids are read straight from EndlessIDs' arrays, and since neighbours are
 * mostly the same block, the answer for the last id is kept. Without EndlessIDs the original code runs.
 */
public final class ChunkSweep {

    /** Block.hasTileEntity(int), which Forge adds. */
    private static final MethodHandle HAS_TILE = hasTile();
    static final boolean ENABLED = DimensionSwitch.enabled("chunkSweep") && endlessIds() && HAS_TILE != null;
    private static final int BLOCKS = 4096;

    /** By class: does it have its own hasTileEntity(int)? Block's own answers with one field, the same for any metadata. */
    private static final Map<Class<?>, Boolean> OWN_ANSWER = new ConcurrentHashMap<Class<?>, Boolean>();

    private ChunkSweep() {}

    private static boolean endlessIds() {
        try {
            Class.forName("com.falsepattern.endlessids.mixin.helpers.SubChunkBlockHook", false, ChunkSweep.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException absent) {
            return false;
        }
    }

    private static MethodHandle hasTile() {
        try {
            return MethodHandles.publicLookup().findVirtual(Block.class, "hasTileEntity", MethodType.methodType(boolean.class, int.class));
        } catch (ReflectiveOperationException absent) {
            return null;
        }
    }

    private static boolean hasTile(Block block, int metadata) {
        try {
            return (boolean) HAS_TILE.invokeExact(block, metadata);
        } catch (RuntimeException | Error thrown) {
            throw thrown;
        } catch (Throwable impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /**
     * ExtendedBlockStorage.removeInvalidBlocks: how many blocks are not air (low half) and how many of them tick at
     * random (high half). -1 when the original has to run, for instance because an id has no block.
     */
    public static int count(ExtendedBlockStorage section) {
        if (!ENABLED || !(section instanceof SubChunkBlockHook)) {
            return -1;
        }
        final Ids ids = new Ids((SubChunkBlockHook) section);
        final Block air = Blocks.field_150350_a;
        int last = -1;
        int step = 0;
        int total = 0;
        for (int i = 0; i < BLOCKS; i++) {
            final int id = ids.at(i);
            if (id != last) {
                final Block block = Block.func_149729_e(id);
                if (block == null) {
                    return -1;
                }
                last = id;
                step = block == air ? 0 : block.func_149653_t() ? 0x10001 : 1;
            }
            total += step;
        }
        return total;
    }

    /** The section, or null when no block in it has a tile entity; both callers skip a null section. */
    public static ExtendedBlockStorage withTiles(ExtendedBlockStorage section) {
        if (!ENABLED || !(section instanceof SubChunkBlockHook)) {
            return section;
        }
        final Ids ids = new Ids((SubChunkBlockHook) section);
        int last = -1;
        boolean byMetadata = false;
        Block block = null;
        for (int i = 0; i < BLOCKS; i++) {
            final int id = ids.at(i);
            if (id != last) {
                last = id;
                block = Block.func_149729_e(id);
                byMetadata = block != null && ownAnswer(block.getClass());
                if (block != null && !byMetadata && hasTile(block, 0)) {
                    return section;
                }
            }
            if (byMetadata && hasTile(block, section.func_76665_b(i & 15, i >> 8, i >> 4 & 15))) {
                return section;
            }
        }
        return null;
    }

    private static boolean ownAnswer(Class<?> type) {
        Boolean own = OWN_ANSWER.get(type);
        if (own == null) {
            try {
                own = type.getMethod("hasTileEntity", int.class).getDeclaringClass() != Block.class;
            } catch (NoSuchMethodException | LinkageError unknown) {
                own = Boolean.TRUE;
            }
            OWN_ANSWER.put(type, own);
        }
        return own;
    }

    private static final int TOP_LAYER = topLayer();

    /** Asks the finished Chunk class, because the class vault can serve it without running any Mixin code. */
    private static int topLayer() {
        for (Method method : Chunk.class.getDeclaredMethods()) {
            if (method.getName().endsWith("$coretweaks$modifyYIterator")) {
                return 15;
            }
        }
        return 14;
    }

    /**
     * Chunk.generateHeightMap: fills the height of each column that has a block that stops light, and returns the
     * lowest of them (Integer.MAX_VALUE if none), or -1 when the original has to run.
     */
    public static int heights(Chunk chunk, ExtendedBlockStorage[] sections, int[] heights) {
        if (!ENABLED) {
            return -1;
        }
        final Ids[] ids = new Ids[sections.length];
        for (int i = 0; i < sections.length; i++) {
            if (sections[i] != null) {
                if (!(sections[i] instanceof SubChunkBlockHook)) {
                    return -1;
                }
                ids[i] = new Ids((SubChunkBlockHook) sections[i]);
            }
        }
        final int airId = Block.func_149682_b(Blocks.field_150350_a);
        int lowest = Integer.MAX_VALUE;
        for (int column = 0; column < 256; column++) {
            final int height = height(chunk, ids, airId, column);
            if (height != 0) {
                heights[column] = height;
                lowest = Math.min(lowest, height);
            }
        }
        return lowest;
    }

    /**
     * One above the highest block of the column (z in the high four bits, x in the low ones) that stops light, or 0. The
     * game's own loop skips the top layer of the highest section; CoreTweaks makes it start there, and so does this one.
     */
    private static int height(Chunk chunk, Ids[] ids, int airId, int column) {
        int top = TOP_LAYER;
        for (int section = ids.length - 1; section >= 0; section--) {
            final Ids blocks = ids[section];
            if (blocks == null) {
                continue;
            }
            for (int y = top; y >= 0; y--) {
                if (blocks.at(y << 8 | column) != airId && chunk.func_150808_b(column & 15, section << 4 | y, column >> 4) != 0) {
                    return (section << 4 | y) + 1;
                }
            }
            top = 15;
        }
        return 0;
    }

    /** The block ids of a section, indexed y, z, x: 8 bits, 4 more, 4 more and 8 more; a missing part ends the number. */
    private static final class Ids {
        private final byte[] low;
        private final byte[] middle;
        private final byte[] high;
        private final byte[] top;

        Ids(SubChunkBlockHook section) {
            low = section.eid$getB1();
            middle = data(section.eid$getB2Low());
            high = middle == null ? null : data(section.eid$getB2High());
            top = high == null ? null : section.eid$getB3();
        }

        private static byte[] data(NibbleArray nibbles) {
            return nibbles == null ? null : nibbles.field_76585_a;
        }

        int at(int i) {
            int id = low[i] & 255;
            if (middle != null) {
                final int shift = (i & 1) << 2;
                id |= (middle[i >> 1] >> shift & 15) << 8;
                if (high != null) {
                    id |= (high[i >> 1] >> shift & 15) << 12;
                    if (top != null) {
                        id |= (top[i] & 255) << 16;
                    }
                }
            }
            return id;
        }
    }
}
