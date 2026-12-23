package net.minecraft.world.chunk.storage;

import net.minecraft.block.Block;

public class ExtendedBlockStorage {
    private final int bottom;
    public final Block[] blocks = new Block[4096];

    public ExtendedBlockStorage(int bottom) {
        this.bottom = bottom;
    }

    public int func_76662_d() {
        return bottom;
    }

    public Block func_150819_a(int x, int y, int z) {
        return blocks[y << 8 | z << 4 | x];
    }
}
