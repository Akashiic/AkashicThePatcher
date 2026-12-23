package journeymap.common.chunk;

import net.minecraft.world.ChunkCoordIntPair;

public class JMChunkSnapshot {
    private final ChunkCoordIntPair pos;

    public JMChunkSnapshot(int x, int z) {
        pos = new ChunkCoordIntPair(x, z);
    }

    public ChunkCoordIntPair getChunkPos() {
        return pos;
    }
}
