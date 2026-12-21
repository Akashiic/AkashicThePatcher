package com.akashic.thepatcher.module.java21;

import com.akashic.thepatcher.util.BundleLog;

/**
 * Stitch layout cache guard for Java 9+ (beta.56).
 *
 * AkashicAsyncCompat's StitchLayoutCache (cache/akashic-thepatcher/stitch-layout-v1) stores the block atlas layout of a
 * Java 8 run. Under Java 21 (lwjgl3ify / RetroFuturaBootstrap) Angelica loads its j21 stitcher, and a layout written by
 * a Java 8 run still matches the fingerprint: the cache HITs and every block gets the wrong UVs (flat teal blocks, log
 * "BlocksAtlasBatch fail-open ... rect=-1,-1"). The Java 21 stitcher also never produces a layout the cache can save
 * ("leaf count 0 != holder count N"), so on Java 9+ the cache can only do harm.
 *
 * beta.56 prepends one call to StitchLayoutCache.isEnabled(): when {@link #blocked()} is true the cache is neither read
 * nor written, with no JVM argument needed. Java 8 keeps the cache exactly as before. Cache files on disk are left as
 * they are (a later Java 8 run can still use them). Kill-switch -Dakashic.stitchCacheJavaGuard.disable=true.
 */
public final class StitchCacheJavaGuard {

    static final String DISABLE = "akashic.stitchCacheJavaGuard.disable";

    private static volatile boolean logged;

    /** True when the stitch layout cache must stay off: a Java 9+ runtime and no kill-switch. */
    public static boolean blocked() {
        if (Boolean.getBoolean(DISABLE) || !isJava9OrNewer(System.getProperty("java.specification.version"))) {
            return false;
        }
        if (!logged) {
            logged = true;
            BundleLog.info("Stitch layout cache off on Java " + System.getProperty("java.specification.version")
                + " (a layout from a Java 8 run breaks block textures here); -D" + DISABLE + "=true restores it.");
        }
        return true;
    }

    /** Java 8 and older report "1.x"; Java 9+ report "9", "17", "21"... An unreadable value counts as Java 8. */
    static boolean isJava9OrNewer(String spec) {
        if (spec == null || spec.isEmpty() || spec.startsWith("1.")) {
            return false;
        }
        int end = 0;
        while (end < spec.length() && Character.isDigit(spec.charAt(end))) {
            end++;
        }
        if (end == 0) {
            return false;
        }
        try {
            return Integer.parseInt(spec.substring(0, end)) >= 9;
        } catch (NumberFormatException tooLong) {
            return true;
        }
    }

    private StitchCacheJavaGuard() {}
}
