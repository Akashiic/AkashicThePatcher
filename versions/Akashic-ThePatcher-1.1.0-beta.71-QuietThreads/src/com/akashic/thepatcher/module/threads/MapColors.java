package com.akashic.thepatcher.module.threads;

import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * JourneyMap takes the color of a block with a tile entity from its textures, each time it draws that block. A color it found is kept,
 * but not that there was none: for a machine whose picture is not in textures/blocks it searched all resource packs again, with an
 * exception for each one, for every such block of the map every two seconds. It now looks again after a minute, or when the
 * resource packs are loaded again.
 */
public final class MapColors {

    private static final long AGAIN = 60_000_000_000L;
    private static final ConcurrentHashMap<Object, Long> MISSING = new ConcurrentHashMap<>();

    private MapColors() {}

    /** In place of containsKey; the get that follows gives null for a color that is missing. */
    public static boolean known(HashMap<?, ?> colors, Object name) {
        if (colors.containsKey(name)) return true;
        final Long since = MISSING.get(name);
        return since != null && System.nanoTime() - since < AGAIN;
    }

    public static float[] found(float[] color, String name) {
        if (color == null) MISSING.put(name, System.nanoTime());
        return color;
    }

    public static void clear(HashMap<?, ?> colors) {
        colors.clear();
        MISSING.clear();
    }
}
