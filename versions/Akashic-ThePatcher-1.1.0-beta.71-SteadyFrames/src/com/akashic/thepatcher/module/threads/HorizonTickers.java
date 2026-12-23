package com.akashic.thepatcher.module.threads;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Distant Horizons keeps three threads for each dimension of the server: one looks 50 times a second if distant terrain must be
 * generated, one 50 times a second if a player asked for distant terrain, and one asks the database 4 times a second which
 * distances must be redone. The pack loads about 60 dimensions, so in a world of one player, and on the server, about 180 threads
 * woke up some 6,000 times a second, nearly always to find nothing.
 *
 * With something to do they keep their pace. After five seconds of nothing the first two look 5 times a second, and the third
 * waits longer after each empty answer, up to 2 seconds.
 */
public final class HorizonTickers {

    static final long IDLE_MS = 200;
    static final long AFTER_NS = TimeUnit.SECONDS.toNanos(5);

    /** Each of these threads belongs to one dimension. */
    private static final class Pace {
        long busy = System.nanoTime();
        boolean asked, found;
        int empty;
    }

    private static final ThreadLocal<Pace> PACE = new ThreadLocal<Pace>() {
        @Override
        protected Pace initialValue() {
            return new Pace();
        }
    };

    private HorizonTickers() {}

    /** In LodRequestModule.tickLoop: the state exists while terrain is generated. */
    public static void generation(long ms, AtomicReference<?> state) throws InterruptedException {
        Thread.sleep(pace(ms, state.get() != null, System.nanoTime()));
    }

    /** In FullDataSourceRequestHandler.tickLoop. */
    public static void requests(long ms, Map<?, ?> pending, Map<?, ?> groups) throws InterruptedException {
        Thread.sleep(pace(ms, !pending.isEmpty() || !groups.isEmpty(), System.nanoTime()));
    }

    static long pace(long ms, boolean busy, long now) {
        final Pace pace = PACE.get();
        if (busy) pace.busy = now;
        return now - pace.busy < AFTER_NS ? ms : Math.max(ms, IDLE_MS);
    }

    /** In FullDataUpdatePropagatorV2.runUpdateQueue, before it asks the database. */
    public static void updates(long ms) throws InterruptedException {
        Thread.sleep(next(ms));
    }

    static long next(long ms) {
        final Pace pace = PACE.get();
        // When its workers are full it does not ask: that is not idle.
        pace.empty = pace.asked && !pace.found ? Math.min(pace.empty + 1, 3) : 0;
        pace.asked = pace.found = false;
        return ms << pace.empty;
    }

    /** What the database answered. */
    public static void answer(Collection<?> positions) {
        final Pace pace = PACE.get();
        pace.asked = true;
        pace.found |= !positions.isEmpty();
    }
}
