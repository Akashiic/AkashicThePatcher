package net.minecraftforge.event.world;

import net.minecraft.world.chunk.Chunk;

public class ChunkEvent extends cpw.mods.fml.common.eventhandler.Event {
    public Chunk getChunk() {
        return null;
    }

    public static class Load extends ChunkEvent {}
}
