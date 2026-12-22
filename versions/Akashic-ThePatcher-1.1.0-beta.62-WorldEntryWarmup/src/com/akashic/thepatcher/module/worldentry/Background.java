package com.akashic.thepatcher.module.worldentry;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.LaunchClassLoader;

/** Called by the classes that WorldEntryTransformer edits. */
public final class Background {

    private static final AtomicBoolean PRINTED = new AtomicBoolean();

    private Background() {
    }

    /** Half of the cores for the item list, which the player may soon want to see. */
    private static final class Soon {
        static final ForkJoinPool POOL = pool("Akashic-NEI-Items-", Math.max(1, Runtime.getRuntime().availableProcessors() / 2));
    }

    /** A quarter for the tooltips, which NEI only reads ahead to make the first search faster. */
    private static final class Later {
        static final ForkJoinPool POOL = pool("Akashic-NEI-Tooltips-", Math.max(1, Runtime.getRuntime().availableProcessors() / 4));
    }

    private static ForkJoinPool pool(String name, int threads) {
        return new ForkJoinPool(threads, pool -> {
            final ForkJoinWorkerThread thread = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
            thread.setName(name + thread.getPoolIndex());
            thread.setPriority(Thread.MIN_PRIORITY);
            thread.setContextClassLoader(Background.class.getClassLoader());
            return thread;
        }, null, false);
    }

    /** A parallel stream runs in the pool of the thread that starts it. Returns when all is done, like the original. */
    public static <T> void forEach(Stream<T> stream, Consumer<? super T> action) {
        Soon.POOL.submit(() -> stream.forEach(action)).join();
    }

    /** The longest that NEI's list waits. A screen with slots ends the wait at once. */
    private static final long CALM_MS = 8_000L;
    private static final AtomicBoolean WAITED = new AtomicBoolean();

    /** NEI reads every item the first time a world opens, on its own thread. That first time lets the world appear before. */
    public static <T> void forEachCalm(Stream<T> stream, Consumer<? super T> action) {
        if (WAITED.compareAndSet(false, true)) {
            try {
                final GameAccess game = new GameAccess((LaunchClassLoader) Background.class.getClassLoader());
                final long end = System.nanoTime() + CALM_MS * 1_000_000L;
                while (System.nanoTime() - end < 0 && !game.containerOpen()) {
                    Thread.sleep(50);
                }
            } catch (InterruptedException restarted) {
                Thread.currentThread().interrupt();
            } catch (ReflectiveOperationException | RuntimeException unexpected) {
                BundleLog.info("World entry: NEI's list does not wait (" + unexpected + ").");
            }
        }
        forEach(stream, action);
    }

    public static <T> void forEachLater(Stream<T> stream, Consumer<? super T> action) {
        Later.POOL.submit(() -> stream.forEach(action)).join();
    }

    /** NEI's plugin pool lives for a second or two, while the player's first frames are drawn. */
    public static int pluginThreads(Runtime runtime) {
        return Math.max(1, runtime.availableProcessors() / 2);
    }

    public static void prepareWorker(Thread worker, ClassLoader context) {
        worker.setContextClassLoader(context);
        worker.setPriority(Thread.MIN_PRIORITY);
    }

    /** NEI's own pool: filters and recipe tables. */
    public static void nameWorker(Thread worker, String name) {
        worker.setName(name);
        worker.setPriority(Thread.MIN_PRIORITY);
    }

    private static final class Ranged {
        final Object map;
        final int size;
        final long until;
        final List<List<?>> keys;

        Ranged(Object map, int size, List<List<?>> keys) {
            this.map = map;
            this.size = size;
            this.keys = keys;
            this.until = System.nanoTime() + RANGED_NS;
        }
    }

    private static final long RANGED_NS = 250_000_000L;
    private static volatile Ranged ranged;

    /**
     * The keys {item, int[]} of Thaumcraft's aspect table, in the table's order. TC4Tweaks' loop skips every other key,
     * after asking the item for its name. Found again when the size changes, and every 250 ms in case one key took the
     * place of another.
     */
    public static List<List<?>> rangedKeys(ConcurrentHashMap<List<?>, ?> table) {
        final Ranged known = ranged;
        if (known != null && known.map == table && known.size == table.size() && System.nanoTime() - known.until < 0) {
            return known.keys;
        }
        final int size = table.size();
        final List<List<?>> keys = new ArrayList<List<?>>();
        for (List<?> key : table.keySet()) {
            if (key.get(1) instanceof int[]) {
                keys.add(key);
            }
        }
        ranged = new Ranged(table, size, keys);
        return keys;
    }

    public static void printOnce(Throwable error) {
        if (PRINTED.compareAndSet(false, true)) {
            error.printStackTrace();
        }
    }
}
