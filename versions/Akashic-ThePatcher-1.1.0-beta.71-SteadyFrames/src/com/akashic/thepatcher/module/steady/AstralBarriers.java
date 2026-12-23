package com.akashic.thepatcher.module.steady;

import am2.blocks.tileentities.TileEntityAstralBarrier;

import net.minecraft.world.World;

/**
 * Each time an enderman teleports, on both sides, Ars Magica 2 asks for the block at 68,921 places to find an astral barrier. In a
 * fight with endermen that was most of the tick. A barrier is a machine, so the lists of machines of the chunks in reach tell at
 * once that there is none, which is nearly always so. If there is one, or a chunk is not loaded, the mod looks for itself as before.
 */
public final class AstralBarriers {

    static final int RANGE = 20;

    /** Not final so that it can be compared inside one game. */
    static boolean enabled = SteadyFrames.enabled("astralBarriers");

    private AstralBarriers() {}

    /** @return true if there is certainly no barrier up to 20 blocks away. */
    public static boolean none(World world, int x, int y, int z) {
        if (!enabled) return false;
        for (int cx = x - RANGE >> 4; cx <= x + RANGE >> 4; cx++) {
            for (int cz = z - RANGE >> 4; cz <= z + RANGE >> 4; cz++) {
                if (!world.func_72863_F().func_73149_a(cx, cz)) return false;
                for (Object te : world.func_72964_e(cx, cz).field_150816_i.values()) {
                    if (te instanceof TileEntityAstralBarrier) return false;
                }
            }
        }
        return true;
    }
}
