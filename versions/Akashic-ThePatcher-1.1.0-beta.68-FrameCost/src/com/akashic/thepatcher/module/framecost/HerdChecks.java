package com.akashic.thepatcher.module.framecost;

import java.util.List;

/**
 * Fossils: every tick, on the client and on the server, each dinosaur looked for plants in the 9,801 positions around it,
 * twice, and for its kind within 64 blocks, twice, and then threw the answers away except once a minute. Now it only looks
 * on that tick.
 *
 * A dinosaur that follows a flock also joined it again on every tick, so the flock's list grew by 20 entries a second for
 * each follower, and the leader walks the whole list on every tick: the longer the session, the slower. Now it joins once.
 */
public final class HerdChecks {

    public static final String DISABLE = "akashic.herdChecks.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final int PERIOD = 1200;

    private HerdChecks() {}

    /** First thing in arePlantsNearby and isThereNearbyTypes. @return whether the answer matters on this tick of its life */
    public static boolean due(int age) {
        return !enabled || age % PERIOD == 0;
    }

    /** In the place of the add to the members of the flock. */
    public static boolean join(List<Object> members, Object dinosaur) {
        return enabled && members.contains(dinosaur) ? false : members.add(dinosaur);
    }
}
