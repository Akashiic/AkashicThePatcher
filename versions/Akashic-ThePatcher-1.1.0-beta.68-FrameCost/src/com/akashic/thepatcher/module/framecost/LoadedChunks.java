package com.akashic.thepatcher.module.framecost;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.world.chunk.Chunk;

/**
 * JourneyMap outlines the loaded chunks of the server by crossing out the edges between two of them. A chunk that is twice
 * in the list of the game (it happens when a dimension loads chunks while it makes them) puts back an edge that was crossed
 * out, the outline does not close, and the server stops with NoSuchElementException.
 */
public final class LoadedChunks {

    private LoadedChunks() {}

    /** The same chunks, each once. */
    public static Collection<Chunk> once(Collection<Chunk> chunks) {
        synchronized (chunks) {
            final Set<Long> seen = new HashSet<>(chunks.size() * 2);
            final List<Chunk> single = new ArrayList<>(chunks.size());
            for (Chunk chunk : chunks) {
                if (seen.add((long) chunk.field_76635_g << 32 | chunk.field_76647_h & 0xFFFFFFFFL)) single.add(chunk);
            }
            return single;
        }
    }
}
