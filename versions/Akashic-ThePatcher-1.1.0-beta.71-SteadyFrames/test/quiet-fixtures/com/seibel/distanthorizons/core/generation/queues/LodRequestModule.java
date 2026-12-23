package com.seibel.distanthorizons.core.generation.queues;

import java.util.concurrent.atomic.AtomicReference;

public class LodRequestModule {
    public final AtomicReference<Object> lodRequestStateRef = new AtomicReference<>();
    public volatile int ticks;

    private void tickLoop() {
        try {
            Thread.sleep(500L);
            while (!Thread.interrupted()) {
                try {
                    Thread.sleep(20L);
                    ticks++;
                } catch (InterruptedException e) {
                    throw e;
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        } catch (InterruptedException e) {
            // closed
        }
    }

    public void run() {
        tickLoop();
    }
}
