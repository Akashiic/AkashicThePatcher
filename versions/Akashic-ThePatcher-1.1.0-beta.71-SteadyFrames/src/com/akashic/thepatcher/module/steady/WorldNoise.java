package com.akashic.thepatcher.module.steady;

import java.util.HashMap;

/**
 * DragonAPI adds noise to the temperature of each place, and keeps one generator for each world. A test left in the mod
 * ("if (gen == null | true)") makes a new generator, 512 numbers shuffled, for every question. RotaryCraft's pipes and
 * machines ask on every tick. SteadyTransformer takes the test out; the same generator gives the same numbers.
 *
 * In single player the thread of the server asks too, and both use one HashMap, so its two uses are guarded here. A
 * generator does not change once made.
 */
public final class WorldNoise {

    /** Not final so that it can be compared inside one game. */
    static boolean enabled = SteadyFrames.enabled("worldNoise");

    private WorldNoise() {}

    /** In the place of HashMap.get: null, as if there were none, while this is off. */
    public static Object get(HashMap<Object, Object> generators, Object world) {
        if (!enabled) return null;
        synchronized (generators) {
            return generators.get(world);
        }
    }

    /** In the place of HashMap.put. */
    public static Object put(HashMap<Object, Object> generators, Object world, Object generator) {
        synchronized (generators) {
            return generators.put(world, generator);
        }
    }
}
