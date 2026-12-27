package com.akashic.thepatcher.module.crowds;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.denfop.Config;

import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * Shocks from bare cables, in the energy net that IndustrialUpgrade puts in the place of the one of IndustrialCraft 2.
 *
 * For each way from a generator to a machine over bare cables it searched, on each tick, who stands near the cables, and noted
 * how strong the shock is. Nothing reads the notes while Config.damagecable is off, and nothing turns that on. They were not cleared
 * either, and kept each animal and player that ever stood there. Without damage there is no search now, and the notes are cleared on
 * each tick. The insulation and the cables that burn through are looked at after it, as before.
 */
public final class CableShocks {

    private CableShocks() {}

    /** In place of the search in EnergyNetLocal.emitEnergyFrom. */
    public static List<?> near(World world, Class<?> type, AxisAlignedBB box) {
        return Config.damagecable ? world.func_72872_a(type, box) : Collections.emptyList();
    }

    /** At the start of EnergyNetLocal.onTickStart, which does this itself when there is damage. */
    public static void start(Map<?, ?> shocks) {
        if (!Config.damagecable && !shocks.isEmpty()) shocks.clear();
    }
}
