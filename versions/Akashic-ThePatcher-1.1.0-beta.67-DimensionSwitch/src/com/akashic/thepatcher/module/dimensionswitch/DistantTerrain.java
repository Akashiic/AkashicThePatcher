package com.akashic.thepatcher.module.dimensionswitch;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

import com.akashic.thepatcher.util.BundleLog;

/**
 * Upper limit for the threads with which Mirai (Distant Horizons) builds distant terrain, on top of its own governor.
 * With its drawing turned off, as the pack ships it, the terrain is only stored for later: one thread is enough. With it
 * on, it gets a quarter of the processor in the first seconds of a world, when the game needs the rest.
 */
public final class DistantTerrain {

    static final boolean ENABLED = DimensionSwitch.enabled("distantTerrainLimit");
    private static final long FIRST_SECONDS = TimeUnit.SECONDS.toNanos(6);
    private static final long LOOK_AGAIN = TimeUnit.SECONDS.toNanos(1);

    private static volatile boolean drawing = true;
    private static volatile long lookedAt;
    private static volatile boolean looked;
    private static volatile Object setting;
    private static volatile Method get;
    private static volatile boolean unknown;

    private DistantTerrain() {}

    /** From MiraiRuntimeGovernor.getEffectiveThreadLimit. */
    public static int limit(int threads) {
        if (!ENABLED) {
            return threads;
        }
        if (!drawing()) {
            return 1;
        }
        return DimensionSwitch.changedWithin(FIRST_SECONDS)
            ? Math.max(1, Math.min(threads, Runtime.getRuntime().availableProcessors() / 4)) : threads;
    }

    private static boolean drawing() {
        final long now = System.nanoTime();
        if (!unknown && (!looked || now - lookedAt > LOOK_AGAIN)) {
            lookedAt = now;
            looked = true;
            try {
                if (setting == null) {
                    final Object entry = Class.forName("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Debugging")
                        .getField("rendererMode").get(null);
                    get = entry.getClass().getMethod("get");
                    setting = entry;
                }
                drawing = !"DISABLED".equals(String.valueOf(get.invoke(setting)));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                unknown = true;
                BundleLog.error("Distant terrain limit: Mirai's drawing setting is not readable; assuming it draws.", error);
            }
        }
        return drawing;
    }
}
