package journeymap.common.chunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.ChunkCoordIntPair;

/** Same calls as the class of JourneyMap; the writing is a list. */
public enum JMChunkCache {
    INSTANCE;

    private final Map<Long, JMChunkSnapshot> memCache = new ConcurrentHashMap<>();
    public final List<JMChunkSnapshot> written = Collections.synchronizedList(new ArrayList<JMChunkSnapshot>());

    private static long key(JMChunkSnapshot snapshot) {
        return ChunkCoordIntPair.func_77272_a(snapshot.getChunkPos().field_77276_a, snapshot.getChunkPos().field_77275_b);
    }

    public synchronized void close() {
        closeSilently();
    }

    private void closeSilently() {
        written.clear();
        memCache.clear();
    }

    public void put(JMChunkSnapshot snapshot) {
        memCache.put(key(snapshot), snapshot);
        written.add(snapshot);
    }

    public void putMemOnly(JMChunkSnapshot snapshot) {
        memCache.put(key(snapshot), snapshot);
    }

    public JMChunkSnapshot getMemOnly(long pos) {
        return memCache.get(pos);
    }

    public void invalidate(ChunkCoordIntPair pos) {
        memCache.remove(ChunkCoordIntPair.func_77272_a(pos.field_77276_a, pos.field_77275_b));
    }
}
