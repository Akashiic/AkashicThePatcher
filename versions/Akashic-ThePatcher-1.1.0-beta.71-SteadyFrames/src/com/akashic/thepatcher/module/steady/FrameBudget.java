package com.akashic.thepatcher.module.steady;

/**
 * How long one frame may spend on the entries of a queue that has to be worked through in order. What does not fit
 * waits for the next frame. The longer the queue has not been emptied, the more each frame gets, so that it never
 * stays behind for good, and so that a loop that waits for the queue inside one frame gets through too.
 */
public final class FrameBudget {

    /** One more ns per frame for each 8 that something has been waiting: 125 ms more after a second. */
    private static final int GROWTH = 8;

    private int frame = -1;
    private long spent;
    private long started;
    private boolean running;
    private long waitingSince;
    private boolean waiting;

    /** Before each entry. True to leave it, and what is behind it, for the next frame; at least one runs in each. */
    public boolean wait(int currentFrame, long now, long budget) {
        count(now);
        if (frame != currentFrame) {
            frame = currentFrame;
            spent = 0L;
        }
        if (spent > budget + (waiting ? (now - waitingSince) / GROWTH : 0L)) {
            if (!waiting) {
                waiting = true;
                waitingSince = now;
            }
            return true;
        }
        started = now;
        running = true;
        return false;
    }

    /** The queue is empty. */
    public void empty(long now) {
        count(now);
        waiting = false;
    }

    private void count(long now) {
        if (running) {
            spent += now - started;
            running = false;
        }
    }
}
