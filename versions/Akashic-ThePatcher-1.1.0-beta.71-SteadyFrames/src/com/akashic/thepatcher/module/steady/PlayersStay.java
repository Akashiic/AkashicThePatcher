package com.akashic.thepatcher.module.steady;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;

/**
 * When a chunk leaves the server, the entities listed in it leave the world. A player who has just been moved far away can still be
 * in that list. The world then stops updating the player for good, and since a player's chunks are sent in that update, no terrain
 * arrives any more until the player joins again (MC-92916). ArchaicFix, as later versions of Forge, puts such a player in the
 * right chunk first; this keeps the player in the world also when that did not work out. The next update sets the chunk right.
 */
public final class PlayersStay {

    private static final boolean ENABLED = SteadyFrames.enabled("playersStay");

    private PlayersStay() {}

    /** The same list when there is no player in it, which is nearly always. */
    public static List<?> without(List<?> leaving) {
        if (!ENABLED) return leaving;
        for (Object entity : leaving) {
            if (entity instanceof EntityPlayer) {
                final List<Object> others = new ArrayList<>();
                for (Object each : leaving) if (!(each instanceof EntityPlayer)) others.add(each);
                return others;
            }
        }
        return leaving;
    }
}
