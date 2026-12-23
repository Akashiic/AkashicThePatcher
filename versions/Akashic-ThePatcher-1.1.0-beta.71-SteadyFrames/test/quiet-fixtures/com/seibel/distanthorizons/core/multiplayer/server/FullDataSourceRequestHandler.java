package com.seibel.distanthorizons.core.multiplayer.server;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class FullDataSourceRequestHandler {
    public final ConcurrentMap<Long, Object> requestGroupsByPos = new ConcurrentHashMap<>();
    public final ConcurrentMap<Long, Object> pendingRequests = new ConcurrentHashMap<>();
    public volatile int ticks;

    private void tickLoop() {
        try {
            while (!Thread.interrupted()) {
                Thread.sleep(20L);
                try {
                    ticks++;
                } catch (RuntimeException e) {
                    e.printStackTrace();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void run() {
        tickLoop();
    }
}
