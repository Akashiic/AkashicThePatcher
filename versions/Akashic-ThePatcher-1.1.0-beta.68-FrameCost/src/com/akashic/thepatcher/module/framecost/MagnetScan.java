package com.akashic.thepatcher.module.framecost;

import java.util.Map;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * Industrial Upgrade: every half second, all the magnets of a world in the same tick, each magnet asks for the machine at
 * each of the 9,261 positions around it, up to three times, only to know whether another magnet is there. The chunks
 * already list their machines, so the same answer takes a look at those. A chunk that is not loaded is not loaded for it.
 */
public final class MagnetScan {

    public static final String DISABLE = "akashic.magnetScan.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final int RADIUS = 10;
    private static final int PERIOD = 10;

    private MagnetScan() {}

    /**
     * Before the original search.
     *
     * @param time the time of the world, as the magnet reads it
     * @return whether another magnet is near, which ends the tick of this one
     */
    public static boolean blocked(TileEntity magnet, Class<?> kind, long time) {
        if (!enabled || time % PERIOD != 0) return false;
        final World world = magnet.func_145831_w();
        final int x = magnet.field_145851_c;
        final int y = magnet.field_145848_d;
        final int z = magnet.field_145849_e;
        for (int cx = x - RADIUS >> 4; cx <= x + RADIUS >> 4; cx++) {
            for (int cz = z - RADIUS >> 4; cz <= z + RADIUS >> 4; cz++) {
                if (!world.func_72863_F().func_73149_a(cx, cz)) continue;
                final Chunk chunk = world.func_72964_e(cx, cz);
                final Map<?, ?> machines = chunk.field_150816_i;
                for (Object machine : machines.values()) {
                    if (machine == magnet || !kind.isInstance(machine)) continue;
                    final TileEntity other = (TileEntity) machine;
                    if (!other.func_145837_r() && Math.abs(other.field_145851_c - x) <= RADIUS
                        && Math.abs(other.field_145848_d - y) <= RADIUS && Math.abs(other.field_145849_e - z) <= RADIUS) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** The time that the original search looks at: never its turn, when blocked() has already answered. */
    public static long time(long time) {
        return enabled ? 1 : time;
    }
}
