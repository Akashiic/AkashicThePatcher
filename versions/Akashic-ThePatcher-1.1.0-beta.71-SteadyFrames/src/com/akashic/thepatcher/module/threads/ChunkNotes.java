package com.akashic.thepatcher.module.threads;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import com.akashic.thepatcher.util.BundleLog;

import journeymap.common.chunk.JMChunkCache;
import journeymap.common.chunk.JMChunkSnapshot;

import net.minecraft.world.ChunkCoordIntPair;

/**
 * JourneyMap keeps a copy of every chunk it maps, compressed, on the disk. It maps a chunk again each time a block or a light in
 * it changes, so beside a machine that turns on and off it packed and wrote the same whole chunk every few seconds.
 *
 * The first copy of a chunk is written at once, as before; the next ones at most once in 30 seconds, always the newest, and at once
 * when the game drops the chunk. The copy in memory, which is the one the map uses, is replaced every time. When the world closes, a
 * copy that was still waiting is dropped, as JourneyMap itself does with its own queue: the disk then has the chunk as it was up to
 * 30 seconds before.
 */
public final class ChunkNotes implements Runnable {

    static final long EVERY_NS = TimeUnit.SECONDS.toNanos(Integer.getInteger("akashic.quietThreads.chunkSeconds", 30));
    private static final int CHECK_MS = 2000;
    /** Only a memory of what was written: when it is full it starts again, and those chunks are written once more. */
    private static final int MOST = 4096;

    /** Both maps belong to the lock of WRITTEN. A chunk is claimed there before its copy goes out, so two never go out at once. */
    private static final Map<Long, Long> WRITTEN = new HashMap<>();
    private static final Map<Long, JMChunkSnapshot> WAITING = new HashMap<>();
    /** Set while a thread puts a copy that waited here. */
    private static final ThreadLocal<Boolean> RELEASING = new ThreadLocal<>();
    private static ScheduledThreadPoolExecutor later;
    private static JMChunkCache owner;

    private ChunkNotes() {}

    /** At the start of put. @return true if the copy waits here, and put has nothing more to do. */
    public static boolean holds(JMChunkCache cache, JMChunkSnapshot snapshot) {
        if (RELEASING.get() != null) return false;
        final Long key = key(snapshot.getChunkPos());
        synchronized (WRITTEN) {
            if (claim(key, System.nanoTime())) {
                WAITING.remove(key);
                return false;
            }
            owner = cache;
            if (WAITING.isEmpty()) check();
            WAITING.put(key, snapshot);
        }
        cache.putMemOnly(snapshot);
        return true;
    }

    /** At the start of invalidate: the game dropped the chunk, and the next one to ask for it reads the disk. */
    public static void dropped(JMChunkCache cache, ChunkCoordIntPair pos) {
        if (RELEASING.get() != null) return;
        final Long key = key(pos);
        final JMChunkSnapshot snapshot;
        synchronized (WRITTEN) {
            snapshot = WAITING.remove(key);
            if (snapshot == null) return;
            WRITTEN.put(key, System.nanoTime());
        }
        release(cache, snapshot);
    }

    /** At the start of closeSilently, which runs with the lock of the cache. */
    public static void closed() {
        synchronized (WRITTEN) {
            WAITING.clear();
            WRITTEN.clear();
        }
    }

    private static Long key(ChunkCoordIntPair pos) {
        return ChunkCoordIntPair.func_77272_a(pos.field_77276_a, pos.field_77275_b);
    }

    private static boolean claim(Long key, long now) {
        final Long last = WRITTEN.get(key);
        if (last != null && now - last < EVERY_NS) return false;
        if (WRITTEN.size() >= MOST) WRITTEN.clear();
        WRITTEN.put(key, now);
        return true;
    }

    private static void release(JMChunkCache cache, JMChunkSnapshot snapshot) {
        RELEASING.set(Boolean.TRUE);
        try {
            cache.put(snapshot);
        } finally {
            RELEASING.remove();
        }
    }

    private static void check() {
        if (later == null) {
            later = new ScheduledThreadPoolExecutor(1, new ThreadFactory() {
                @Override
                public Thread newThread(Runnable work) {
                    final Thread thread = new Thread(work, "Akashic-ChunkNotes");
                    thread.setDaemon(true);
                    thread.setPriority(Thread.MIN_PRIORITY);
                    return thread;
                }
            });
            later.setKeepAliveTime(10, TimeUnit.SECONDS);
            later.allowCoreThreadTimeOut(true);
        }
        later.schedule(new ChunkNotes(), CHECK_MS, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        try {
            final JMChunkCache cache;
            synchronized (WRITTEN) {
                cache = owner;
            }
            // With the lock of the cache, so that the world cannot close, and another one open, between the two steps.
            synchronized (cache) {
                for (JMChunkSnapshot snapshot : due(System.nanoTime())) {
                    final Long key = key(snapshot.getChunkPos());
                    final boolean remembered = cache.getMemOnly(key) != null;
                    release(cache, snapshot);
                    if (!remembered) forget(cache, snapshot.getChunkPos());
                    // put also replaced the copy in memory. If a newer one came in the meantime it waits here, and goes back there.
                    final JMChunkSnapshot newer;
                    synchronized (WRITTEN) {
                        newer = WAITING.get(key);
                    }
                    if (newer != null) cache.putMemOnly(newer);
                }
            }
        } catch (RuntimeException e) {
            BundleLog.warn("JourneyMap chunk copy not written: " + e);
        }
        synchronized (WRITTEN) {
            if (!WAITING.isEmpty()) check();
        }
    }

    /** JourneyMap had no copy in memory any more, so it does not get one now. */
    private static void forget(JMChunkCache cache, ChunkCoordIntPair pos) {
        RELEASING.set(Boolean.TRUE);
        try {
            cache.invalidate(pos);
        } finally {
            RELEASING.remove();
        }
    }

    private static List<JMChunkSnapshot> due(long now) {
        final List<JMChunkSnapshot> due = new ArrayList<>();
        synchronized (WRITTEN) {
            for (Iterator<Map.Entry<Long, JMChunkSnapshot>> i = WAITING.entrySet().iterator(); i.hasNext();) {
                final Map.Entry<Long, JMChunkSnapshot> entry = i.next();
                if (!claim(entry.getKey(), now)) continue;
                due.add(entry.getValue());
                i.remove();
            }
        }
        return due;
    }
}
