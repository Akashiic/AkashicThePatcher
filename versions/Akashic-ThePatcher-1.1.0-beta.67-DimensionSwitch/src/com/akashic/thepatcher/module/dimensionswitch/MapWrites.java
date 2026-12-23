package com.akashic.thepatcher.module.dimensionswitch;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * FTB Chunks saves its map regions on one thread and lets two wait; the third made the game itself wait, up to 0.9 s when
 * a dimension change saves several. Sixteen may wait now (4 MB each). The thread does not keep the game open, so when the
 * game closes, up to five seconds are given to what is still waiting.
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
        final Semaphore permits = new Semaphore(WAITING);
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
}
