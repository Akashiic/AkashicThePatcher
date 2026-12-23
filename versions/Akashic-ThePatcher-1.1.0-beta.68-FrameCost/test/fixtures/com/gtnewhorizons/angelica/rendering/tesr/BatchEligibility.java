package com.gtnewhorizons.angelica.rendering.tesr;

/** What Angelica says about the renderer that is running. */
public final class BatchEligibility {
    public static boolean allowed;
    public static int open;

    public static boolean batchingAllowed() {
        return allowed;
    }

    public static void beginExpectedDraws(long draws) {
        open++;
    }

    public static void endExpectedDraws(long draws) {
        open--;
    }
}
