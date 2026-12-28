package org.lwjgl.openal;
import java.nio.*;
import java.util.*;
/** A sound card that only keeps the queues: a queued buffer plays for as long as its bytes last, 20 times faster. */
public final class AL10 {
    static final int INITIAL = 4113, PLAYING = 4114, PAUSED = 4115, STOPPED = 4116;
    static final class Source { int state = INITIAL; final ArrayDeque<Integer> queue = new ArrayDeque<>(); int done; long since; }
    static final Map<Integer, Source> SOURCES = new HashMap<>();
    static final Map<Integer, Integer> BUFFERS = new HashMap<>();
    static int next = 1;
    public static long played;
    static void advance(Source s) {
        long now = System.nanoTime();
        while (s.state == PLAYING) {
            if (s.done == s.queue.size()) { s.state = STOPPED; return; }
            int i = 0, bytes = 0;
            for (int b : s.queue) if (i++ == s.done) bytes = BUFFERS.getOrDefault(b, 0);
            long nanos = bytes * 1000000000L / (44100 * 4) / 20;
            if (now - s.since < nanos) return;
            s.since += nanos; s.done++; played += bytes;
        }
    }
    static Source of(int id) { return SOURCES.computeIfAbsent(id, k -> new Source()); }
    public static synchronized void alBufferData(int b, int f, ByteBuffer d, int r) { BUFFERS.put(b, d.remaining()); }
    public static void alDeleteBuffers(IntBuffer b) {}
    public static void alDeleteSources(IntBuffer b) {}
    public static void alDopplerFactor(float f) {}
    public static void alDopplerVelocity(float f) {}
    public static synchronized void alGenBuffers(IntBuffer b) { for (int i = b.position(); i < b.limit(); i++) b.put(i, next++); }
    public static synchronized void alGenSources(IntBuffer b) { alGenBuffers(b); }
    public static int alGetBufferi(int b, int p) { return 16; }
    public static int alGetError() { return 0; }
    public static synchronized int alGetSourcei(int s, int p) {
        Source o = of(s); advance(o);
        return p == 4112 ? o.state : p == 4118 ? o.done : p == 4117 ? o.queue.size() : 0;
    }
    public static boolean alIsBuffer(int b) { return true; }
    public static void alListener(int p, FloatBuffer b) {}
    public static void alListenerf(int p, float f) {}
    public static void alSource(int s, int p, FloatBuffer b) {}
    public static synchronized void alSourcePause(int s) { advance(of(s)); of(s).state = PAUSED; }
    public static synchronized void alSourcePlay(int s) { Source o = of(s); if (o.state != PAUSED) o.done = 0; o.state = PLAYING; o.since = System.nanoTime(); }
    public static synchronized void alSourceQueueBuffers(int s, IntBuffer b) { for (int i = b.position(); i < b.limit(); i++) of(s).queue.add(b.get(i)); }
    public static void alSourceRewind(int s) { of(s).state = INITIAL; }
    public static synchronized void alSourceStop(int s) { Source o = of(s); o.state = STOPPED; o.done = o.queue.size(); }
    public static void alSourceStop(IntBuffer b) {}
    public static synchronized void alSourceUnqueueBuffers(int s, IntBuffer b) { Source o = of(s); for (int i = b.position(); i < b.limit() && o.done > 0; i++) { b.put(i, o.queue.poll()); o.done--; } }
    public static void alSourcef(int s, int p, float f) {}
    public static void alSourcei(int s, int p, int v) { if (p == 4105 && v == 0) synchronized (AL10.class) { of(s).queue.clear(); of(s).done = 0; } }
}
