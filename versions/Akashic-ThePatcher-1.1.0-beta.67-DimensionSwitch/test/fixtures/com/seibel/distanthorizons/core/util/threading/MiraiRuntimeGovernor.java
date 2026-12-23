package com.seibel.distanthorizons.core.util.threading;

/** The shape of the method that beta.67 edits. */
public final class MiraiRuntimeGovernor {
    private static volatile int effectiveLimit = -1;

    public static int getEffectiveThreadLimit(int configured) {
        if (effectiveLimit < 1) {
            return Math.max(1, configured);
        }
        return Math.max(1, Math.min(configured, effectiveLimit));
    }
}
