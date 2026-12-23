package com.akashic.thepatcher.module.dimensionswitch;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * FTB Chunks saves its map regions on one thread and lets two wait; the third made the game itself wait, up to 0.9 s when
 * a dimension change saves several. Sixteen may wait now (4 MB each). The thread does not keep the game open, so when the
 * game closes, up to five seconds are given to what is still waiting.
 *
 * Nobody waits for a turn for long either, because that could freeze the game for good on leaving a world: the game saves
 * every region while it holds the lock of its scheduled tasks, and the thread that frees the turns stops at that same
 * lock when it hands over a finished map picture.
 */
public final class MapWrites {

    static final boolean ENABLED = DimensionSwitch.enabled("mapWrites");
    private static final int WAITING = 16;

    private MapWrites() {}

    /** Replaces the permits that MapRegionData creates. */
    public static Semaphore permits(Semaphore original) {
        if (!ENABLED) {
            return original;
        }
        final Semaphore permits = new Turns();
        final Thread last = new Thread("Akashic FTB Chunks last writes") {
            @Override
            public void run() {
                try {
                    permits.tryAcquire(WAITING, 5, TimeUnit.SECONDS);
                } catch (InterruptedException closing) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        Runtime.getRuntime().addShutdownHook(last);
        return permits;
    }

    private static final class Turns extends Semaphore {

        private static final long serialVersionUID = 1L;

        Turns() {
            super(WAITING);
        }

        /** After a tenth of a second the write joins the queue anyway; its release makes the count right again. */
        @Override
        public void acquire() throws InterruptedException {
            if (!tryAcquire(100, TimeUnit.MILLISECONDS)) {
                reducePermits(1);
            }
        }
    }
}
