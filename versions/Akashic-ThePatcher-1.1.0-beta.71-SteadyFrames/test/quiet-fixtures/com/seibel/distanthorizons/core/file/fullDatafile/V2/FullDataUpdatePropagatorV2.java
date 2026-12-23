package com.seibel.distanthorizons.core.file.fullDatafile.V2;

import java.util.ArrayList;

public class FullDataUpdatePropagatorV2 {
    public static class Repo {
        public volatile int asked, waiting;

        public ArrayList<Long> getPositionsToUpdate(int x, int z, int most) {
            asked++;
            final ArrayList<Long> positions = new ArrayList<>();
            if (waiting > 0) {
                waiting--;
                positions.add(1L);
            }
            return positions;
        }

        public ArrayList<Long> getChildPositionsToUpdate(int x, int z, int most) {
            return new ArrayList<>();
        }
    }

    public final Repo repo = new Repo();
    public volatile boolean closed, full;
    public volatile int rounds;

    private void runUpdateQueue() {
        while (!closed && !Thread.interrupted()) {
            try {
                Thread.sleep(250L);
                rounds++;
                runParentUpdates(0);
                runChildUpdates(0);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void runParentUpdates(int x) {
        if (full) return;
        final ArrayList<Long> positions = repo.getPositionsToUpdate(x, x, 10);
        for (Long each : positions) each.longValue();
    }

    private void runChildUpdates(int x) {
        if (full) return;
        final ArrayList<Long> positions = repo.getChildPositionsToUpdate(x, x, 10);
        for (Long each : positions) each.longValue();
    }

    public void run() {
        runUpdateQueue();
    }
}
