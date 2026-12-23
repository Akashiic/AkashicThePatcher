package com.gtnewhorizons.angelica.rendering.tesr;

import java.util.ArrayList;
import java.util.List;

/** What Angelica says about the renderer that is running. */
public final class BatchEligibility {
    /** What a renderer turns out to be when it ends. */
    public static byte verdict;
    public static final List<String> log = new ArrayList<>();

    public static boolean batchingAllowed() {
        return false;
    }

    public static boolean begin(byte state, long draws) {
        log.add("begin " + state);
        return state == 1;
    }

    public static byte end(byte state, long draws) {
        log.add("end " + state);
        return verdict;
    }

    public static void onStateChange(Object renderer, byte state) {
        log.add("change " + state);
    }
}
