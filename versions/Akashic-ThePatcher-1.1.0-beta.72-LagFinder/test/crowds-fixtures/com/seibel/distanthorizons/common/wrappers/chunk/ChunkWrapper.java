package com.seibel.distanthorizons.common.wrappers.chunk;

import net.minecraft.world.chunk.Chunk;

public class ChunkWrapper {
    public static int made;

    public ChunkWrapper(Chunk chunk, Object level) {
        made++;
    }
}
