package com.akashic.thepatcher.module.profiler;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GLContext;

/**
 * How long after the game the graphics card finishes each frame. A small delay means that the card waits for the
 * processor; a delay near the length of the frame means that the card is what is slow.
 *
 * Asking the card what time it is makes the game wait for it (about 5 ms on an Intel UHD), so that is done only now and
 * then, to learn how far its clock is from the one of Java.
 */
final class GpuDelay {

    private static final int RING = 8;
    /** The two clocks drift apart by some microseconds per second. */
    private static final long CLOCKS_NS = 20000000000L;

    private final int[] queries = new int[RING];
    private final long[] issued = new long[RING];
    /** Clock of the card minus nanoTime, and when that was read. */
    private long ahead;
    private long compared;
    private int next;
    private int waiting;
    private boolean ready;
    private boolean failed;
    long total;
    long worst;
    int count;

    /** Client thread, at the end of a frame. */
    void frame() {
        if (failed) return;
        try {
            if (!ready) {
                if (!GLContext.getCapabilities().OpenGL33) {
                    failed = true;
                    return;
                }
                for (int i = 0; i < RING; i++) queries[i] = GL15.glGenQueries();
                ready = true;
            }
            while (waiting > 0) {
                final int oldest = (next - waiting + RING) % RING;
                if (GL15.glGetQueryObjecti(queries[oldest], GL15.GL_QUERY_RESULT_AVAILABLE) == 0) break;
                final long delay = GL33.glGetQueryObjecti64(queries[oldest], GL15.GL_QUERY_RESULT) - issued[oldest];
                waiting--;
                if (delay < 0) continue;
                total += delay;
                worst = Math.max(worst, delay);
                count++;
            }
            if (waiting == RING) return;
            if (compared == 0 || System.nanoTime() - compared > CLOCKS_NS) {
                final long card = GL32.glGetInteger64(GL33.GL_TIMESTAMP);
                compared = System.nanoTime();
                ahead = card - compared;
            }
            issued[next] = System.nanoTime() + ahead;
            GL33.glQueryCounter(queries[next], GL33.GL_TIMESTAMP);
            next = (next + 1) % RING;
            waiting++;
        } catch (Throwable e) {
            failed = true;
        }
    }

    void close() {
        if (!ready) return;
        ready = false;
        failed = true;
        for (int query : queries) GL15.glDeleteQueries(query);
    }
}
