package com.gtnewhorizons.angelica.rendering.tesr;

import java.util.ArrayList;
import java.util.List;

/** What Angelica says about the renderer that is running. */
public final class BatchEligibility {
    public static boolean allowed;
    public static int open;
    /** What a renderer turns out to be when it ends. */
    public static byte verdict;
    public static final List<String> log = new ArrayList<>();

    public static boolean batchingAllowed() {
        return allowed;
    }

    public static boolean begin(byte state, long draws) {
        log.add("begin " + state);
        return allowed = state == 1;
    }

    public static byte end(byte state, long draws) {
        log.add("end " + state);
        allowed = false;
        return verdict;
    }

    public static void onStateChange(Object renderer, byte state) {
        log.add("change " + state);
    }

    public static void beginExpectedDraws(long draws) {
        open++;
    }

    public static void endExpectedDraws(long draws) {
        open--;
    }
}
