package net.minecraftforge.event.world;

import net.minecraft.world.chunk.Chunk;

public class ChunkEvent extends WorldEvent {
    private final Chunk chunk;

    public ChunkEvent(Chunk chunk) {
        super(chunk.field_76637_e);
        this.chunk = chunk;
    }

    public Chunk getChunk() {
        return chunk;
    }

    public static class Load extends ChunkEvent {
        public Load(Chunk chunk) {
            super(chunk);
        }
    }
}
