package net.minecraftforge.event.world;

import net.minecraft.world.chunk.Chunk;

public class ChunkDataEvent extends ChunkEvent {
    public ChunkDataEvent(Chunk chunk) {
        super(chunk);
    }

    public static class Save extends ChunkDataEvent {
        public Save(Chunk chunk) {
            super(chunk);
        }
    }
}
