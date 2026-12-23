package Reika.ChromatiCraft.Block;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import Reika.DragonAPI.Instantiable.Data.Maps.MultiMap;
import net.minecraft.world.World;

public class BlockFakeSky {
    public static int keys;
    private static final SkyCache skyCache = new SkyCache();

    public static boolean isForcedSky(World world, int x, int y, int z) {
        return skyCache.isForcedSky(world, x, y, z);
    }

    public static void clearCache() {
        skyCache.data.clear();
    }

    /** Under a block of false sky at y every block down to the floor sees the sky. */
    public static void add(World world, int x, int floor, int y, int z) {
        skyCache.data.addValue(key(world, x, z), new int[] {floor, y});
    }

    private static List<Object> key(World world, int x, int z) {
        keys++;
        return Arrays.<Object>asList(System.identityHashCode(world), x, z);
    }

    private static class SkyCache {
        private final MultiMap<List<Object>, int[]> data = new MultiMap<>();

        public boolean isForcedSky(World world, int x, int y, int z) {
            final Collection<int[]> found = data.get(key(world, x, z));
            if (found == null) return false;
            for (int[] each : found) if (y >= each[0] && y <= each[1]) return true;
            return false;
        }
    }
}
