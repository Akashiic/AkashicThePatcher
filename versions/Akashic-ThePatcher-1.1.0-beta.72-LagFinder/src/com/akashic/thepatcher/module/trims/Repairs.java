package com.akashic.thepatcher.module.trims;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;

import codechicken.nei.recipe.TemplateRecipeHandler;

/**
 * The first recipe of a session. After a world opens, a thread of NEI tries each tool on each material for its table of repairs, which
 * takes from seconds to half a minute, on all threads of the pool that finds recipes and filters the list of items. A recipe
 * opened meanwhile stopped the game: it built the same table again, and waited behind the first one. It was 28 seconds in the test.
 *
 * The table has threads of its own now, and counts as empty until it is there: the recipes of the anvil show up later than the others,
 * and nobody waits. (Opened before NEI had its list, a recipe left an empty table for the whole session.) Recipes that the
 * player asked for are found by threads of normal priority. The table of fuels, which the first recipe also made and waited
 * for, is made before the repairs.
 */
public final class Repairs {

    private Repairs() {}

    private static ForkJoinPool pool(final String name, int threads, final int priority) {
        return new ForkJoinPool(Math.max(1, threads), new ForkJoinPool.ForkJoinWorkerThreadFactory() {
            @Override
            public ForkJoinWorkerThread newThread(ForkJoinPool pool) {
                final ForkJoinWorkerThread thread = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
                thread.setName(name + thread.getPoolIndex());
                thread.setPriority(priority);
                thread.setContextClassLoader(Repairs.class.getClassLoader());
                return thread;
            }
        }, null, false);
    }

    private static final class Ahead {
        static final ForkJoinPool POOL = pool("Akashic-NEI-Ahead-", Runtime.getRuntime().availableProcessors() / 4, Thread.MIN_PRIORITY);
    }

    private static final class Asked {
        /** The client thread waits meanwhile. */
        static final ForkJoinPool POOL = pool("Akashic-NEI-Recipes-", Runtime.getRuntime().availableProcessors() - 1, Thread.NORM_PRIORITY);
    }

    /** At the start of the method that builds the table, which only NEI's own thread runs now. */
    public static void started() {
        TemplateRecipeHandler.findFuelsOnceParallel();
    }

    /** In place of NEI's pool, for the table of repairs. */
    public static ForkJoinPool ahead() {
        return Ahead.POOL;
    }

    /** In place of NEI's pool, for the search of recipes. */
    public static ForkJoinPool asked() {
        return Asked.POOL;
    }

    /** The table where recipes are read from it, and where a new handler asks if it has to build it. */
    public static List<?> orEmpty(List<?> table) {
        return table == null ? Collections.emptyList() : table;
    }
}
