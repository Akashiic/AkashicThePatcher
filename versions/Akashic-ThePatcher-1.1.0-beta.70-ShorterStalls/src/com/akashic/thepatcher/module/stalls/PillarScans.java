package com.akashic.thepatcher.module.stalls;

import net.minecraft.tileentity.TileEntity;

/**
 * Every two seconds, all in the same tick, each ender pillar of Extra Utilities goes through every machine of the chunks
 * around it. In the game of the player the answer only serves the particles of a pillar at work, which has metadata 3. The
 * others now search when they start to work.
 */
public final class PillarScans {

    public static final String DISABLE = "akashic.pillarScans.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private PillarScans() {}

    /** First thing in TileEnderPillar.getNearbyTiles. @return whether nothing will use the answer */
    public static boolean idle(TileEntity pillar) {
        return enabled && pillar.func_145831_w().field_72995_K && pillar.func_145832_p() != 3;
    }
}
