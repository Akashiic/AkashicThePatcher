package net.minecraft.world.chunk;

import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

public class Chunk {
    public final ExtendedBlockStorage[] parts = new ExtendedBlockStorage[16];

    public ExtendedBlockStorage[] func_76587_i() {
        return parts;
    }
}
