package com.akashic.thepatcher.module.startupspeed;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.akashic.thepatcher.util.BundleLog;

/**
 * Small downloads that mods make on the loading thread (donator lists, capes, version checks).
 *
 * prefetch(): Reika's donator lists are read while the mod loads, so they are downloaded ahead of time and handed over
 * by takeLines(). defer(): results that nothing reads before the menu are fetched on a worker thread.
 */
public final class StartupNet {

    static final String REIKA = "https://reikasminecraft.overminddl1.com/Donator/";
    private static final String[] LISTS = {"patreon_Reika.txt", "donators_dragonapi.txt", "donators_rotarycraft.txt",
        "donators_chromaticraft.txt", "donators_reactorcraft.txt", "donators_electricraft.txt"};
    private static final int TIMEOUT_MS = 8000;

    private static final Map<String, Future<List<String>>> LINES = new ConcurrentHashMap<String, Future<List<String>>>();
    private static final AtomicInteger THREADS = new AtomicInteger();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3, new ThreadFactory() {
        @Override
        public Thread newThread(Runnable task) {
            final Thread thread = new Thread(task, "Akashic-StartupNet-" + THREADS.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    });

    private StartupNet() {
    }

    static void prefetch() {
        for (String list : LISTS) {
            final String address = REIKA + list;
            LINES.put(address, POOL.submit(() -> read(address)));
        }
    }

    private static List<String> read(String address) throws Exception {
        final HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        try (BufferedReader reader =
            new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            final List<String> lines = new ArrayList<String>();
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                lines.add(line);
            }
            return lines;
        }
    }

    /** Whether this address was downloaded ahead; the caller then uses takeLines instead of its own request. */
    public static boolean has(URL url) {
        return url != null && LINES.containsKey(url.toString());
    }

    /** The lines, or null when the download failed, which is what DragonAPI's own reader returns in that case. */
    public static List<String> takeLines(URL url) {
        final Future<List<String>> download = LINES.remove(url.toString());
        if (download == null) {
            return null;
        }
        try {
            return download.get(TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception failed) {
            BundleLog.info("Startup downloads: " + url + " not available (" + failed + ").");
        }
        download.cancel(true);
        return null;
    }

    /** Runs the original body of a patched method on a worker thread. */
    public static void defer(final Class<?> owner, final String method, final Object self, final Object[] args) {
        POOL.execute(() -> {
            try {
                for (Method m : owner.getDeclaredMethods()) {
                    if (m.getName().equals(method)) {
                        m.setAccessible(true);
                        m.invoke(self, args);
                        return;
                    }
                }
                BundleLog.info("Startup downloads: " + owner.getName() + "." + method + " is missing.");
            } catch (InvocationTargetException error) {
                BundleLog.error("Startup downloads: " + owner.getName() + " failed.", error.getCause());
            } catch (Exception error) {
                BundleLog.error("Startup downloads: " + owner.getName() + " failed.", error);
            }
        });
    }
}
