package net.minecraft.world;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/** Blocks, the time, and how often a chunk was asked for. */
public class World {
    public WorldProvider field_73011_w = new WorldProvider();
    public boolean field_72995_K;
    public long time;
    public long waitNanos;
    public int looks;
    public final Map<Long, Integer> asked = new HashMap<>();
    private final Map<Long, Chunk> chunks = new HashMap<>();

    private Chunk chunk(int x, int z) {
        return chunks.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, key -> new Chunk());
    }

    public Chunk func_72964_e(int x, int z) {
        looks++;
        asked.merge((long) x << 32 | z & 0xFFFFFFFFL, 1, Integer::sum);
        final long since = System.nanoTime();
        while (System.nanoTime() - since < waitNanos) {}
        return chunk(x, z);
    }

    public int func_72957_l(int x, int y, int z) {
        return (x * 7 + y * 3 + z) & 15;
    }

    public long func_82737_E() {
        return time;
    }

    public Block func_147439_a(int x, int y, int z) {
        final ExtendedBlockStorage part = chunk(x >> 4, z >> 4).parts[y >> 4];
        return part == null ? null : part.func_150819_a(x & 15, y & 15, z & 15);
    }

    public void set(int x, int y, int z, Block block) {
        final ExtendedBlockStorage[] parts = chunk(x >> 4, z >> 4).parts;
        if (parts[y >> 4] == null) parts[y >> 4] = new ExtendedBlockStorage(y >> 4 << 4);
        parts[y >> 4].blocks[(y & 15) << 8 | (z & 15) << 4 | x & 15] = block;
    }
}
