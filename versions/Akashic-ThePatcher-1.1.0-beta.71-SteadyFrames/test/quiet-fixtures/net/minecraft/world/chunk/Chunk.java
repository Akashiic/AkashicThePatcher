package net.minecraft.world.chunk;

import net.minecraft.world.World;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

public class Chunk {
    public final ExtendedBlockStorage[] parts = new ExtendedBlockStorage[16];
    public World field_76637_e;
    public int field_76635_g, field_76647_h;
    public final int[] field_76634_f = new int[256];

    public ExtendedBlockStorage[] func_76587_i() {
        return parts;
    }
}
