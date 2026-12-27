package com.seibel.distanthorizons.common.commonMixins;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper;

import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

public class MixinChunkMapCommon {
    public static int saved;

    public static void onChunkSave(WorldServer world, Chunk chunk) {
        saved++;
        new ChunkWrapper(chunk, world);
    }
}
