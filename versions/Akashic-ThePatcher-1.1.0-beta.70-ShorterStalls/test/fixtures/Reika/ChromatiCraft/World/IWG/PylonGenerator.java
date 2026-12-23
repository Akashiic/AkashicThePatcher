package Reika.ChromatiCraft.World.IWG;

import Reika.ChromatiCraft.Registry.CrystalElement;
import Reika.DragonAPI.Instantiable.Data.Immutable.WorldLocation;
import java.util.Collection;
import java.util.EnumMap;
import net.minecraft.world.World;

/** As in ChromatiCraft V33b. */
public class PylonGenerator {
    public static final PylonGenerator instance = new PylonGenerator();
    private final EnumMap<CrystalElement, Collection<PylonEntry>> colorCache = new EnumMap<>(CrystalElement.class);

    public Collection<PylonEntry> of(CrystalElement color, Collection<PylonEntry> set) {
        if (set != null) colorCache.put(color, set);
        return colorCache.get(color);
    }

    public PylonEntry getNearestPylonSpawn(World world, double x, double y, double z, CrystalElement e) {
        Collection<PylonEntry> c = this.colorCache.get(e);
        if (c == null) return null;
        double dist = Double.POSITIVE_INFINITY;
        PylonEntry close = null;
        for (PylonEntry loc : c) {
            if (loc.location.dimensionID == world.field_73011_w.field_76574_g) {
                double d = loc.location.getDistanceTo(x, y, z);
                if (d < dist) {
                    dist = d;
                    close = loc;
                }
            }
        }
        return close;
    }

    public static class PylonEntry {
        public final WorldLocation location;

        public PylonEntry(WorldLocation location) {
            this.location = location;
        }
    }
}
