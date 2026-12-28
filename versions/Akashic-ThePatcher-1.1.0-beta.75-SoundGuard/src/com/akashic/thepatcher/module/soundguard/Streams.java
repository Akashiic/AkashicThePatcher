package com.akashic.thepatcher.module.soundguard;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** What the changed classes call, see SoundGuardTransformer. */
public final class Streams {

    private static final long FIRST_WAIT = 100000000L;
    private static final int LONGEST = 8;

    private static final Map<Object, long[]> FAILED = new WeakHashMap<Object, long[]>();

    /**
     * A looped sound that could not be opened is asked for again every 20 ms. The first time it may be only bad luck, so the
     * wait starts at 0.1 s; it doubles up to 25.6 s.
     */
    public static boolean mayOpen(Object codec) {
        synchronized (FAILED) {
            final long[] failure = FAILED.get(codec);
            return failure == null || System.nanoTime() - failure[1] >= 0;
        }
    }

    public static void opened(boolean opened, Object codec) {
        synchronized (FAILED) {
            if (opened) {
                FAILED.remove(codec);
                return;
            }
            long[] failure = FAILED.get(codec);
            if (failure == null) FAILED.put(codec, failure = new long[2]);
            failure[1] = System.nanoTime() + (FIRST_WAIT << failure[0]);
            if (failure[0] < LONGEST) failure[0]++;
        }
    }

    /** What SyncState.pageout gave: 1 for a page, -1 for bytes that are none and were left out, 0 when it needs more of the file. */
    public static boolean nothingLeft(int page) {
        return page == 0;
    }

    /** SuperTiC knows no effect for this material: 0, its own number for none. */
    public static Object effect(HashMap<?, ?> effects, Object material) {
        final Object effect = effects.get(material);
        return effect == null ? (Object) Integer.valueOf(0) : effect;
    }

    private Streams() {}
}
