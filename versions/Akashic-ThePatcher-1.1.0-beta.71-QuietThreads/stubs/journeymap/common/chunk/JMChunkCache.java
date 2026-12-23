package journeymap.common.chunk;

import net.minecraft.world.ChunkCoordIntPair;

public enum JMChunkCache {
    INSTANCE;

    public native void put(JMChunkSnapshot snapshot);

    public native void putMemOnly(JMChunkSnapshot snapshot);

    public native JMChunkSnapshot getMemOnly(long pos);

    public native void invalidate(ChunkCoordIntPair pos);
}
