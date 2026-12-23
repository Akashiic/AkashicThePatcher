package com.akashic.thepatcher.module.stalls;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Map;

import com.akashic.thepatcher.util.BundleLog;

import Reika.ChromatiCraft.Registry.CrystalElement;
import Reika.ChromatiCraft.World.IWG.PylonGenerator;
import Reika.ChromatiCraft.World.IWG.PylonGenerator.PylonEntry;
import net.minecraft.world.World;

/**
 * For the glow of a pylon on the screen, ChromatiCraft looks for the nearest one of each of the 16 colors on every frame,
 * among all the pylons known in all the dimensions. If the second nearest is ten blocks farther than the first, the first
 * is still the nearest until the player has moved five, so the search waits until then, or for a second.
 */
public final class NearestPylons {

    public static final String DISABLE = "akashic.nearestPylons.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);
    private static final long LIFE_NS = 1000000000L;

    /** Only the game's thread draws, so nothing here is shared. */
    private static final Answer[] answers = new Answer[16];
    private static Field pylons;
    /** For tests. */
    static int searches;

    private NearestPylons() {}

    /** In the place of getNearestPylonSpawn in FullScreenOverlayRenderer.renderPylonAura. */
    public static PylonEntry find(PylonGenerator generator, World world, double x, double y, double z, CrystalElement color) {
        if (!enabled) return generator.getNearestPylonSpawn(world, x, y, z, color);
        final Collection<?> all;
        try {
            if (pylons == null) {
                final Field field = PylonGenerator.class.getDeclaredField("colorCache");
                field.setAccessible(true);
                pylons = field;
            }
            all = (Collection<?>) ((Map<?, ?>) pylons.get(generator)).get(color);
        } catch (ReflectiveOperationException | ClassCastException e) {
            enabled = false;
            BundleLog.error("The nearest pylon is searched on every frame again.", e);
            return generator.getNearestPylonSpawn(world, x, y, z, color);
        }
        if (all == null) return null;
        final int dimension = world.field_73011_w.field_76574_g;
        Answer answer = answers[color.ordinal()];
        if (answer == null || !answer.holds(all, dimension, x, y, z)) {
            answers[color.ordinal()] = answer = new Answer(all, dimension, x, y, z);
            searches++;
        }
        return answer.nearest;
    }

    private static final class Answer {
        private final Collection<?> all;
        private final int size, dimension;
        private final double x, y, z, margin;
        private final long since = System.nanoTime();
        final PylonEntry nearest;

        Answer(Collection<?> all, int dimension, double x, double y, double z) {
            double first = Double.POSITIVE_INFINITY, second = Double.POSITIVE_INFINITY;
            PylonEntry close = null;
            for (Object one : all) {
                final PylonEntry pylon = (PylonEntry) one;
                if (pylon.location.dimensionID != dimension) continue;
                final double distance = pylon.location.getDistanceTo(x, y, z);
                if (distance < first) {
                    second = first;
                    first = distance;
                    close = pylon;
                } else if (distance < second) {
                    second = distance;
                }
            }
            this.all = all;
            this.size = all.size();
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.nearest = close;
            this.margin = close == null ? Double.POSITIVE_INFINITY : (second - first) / 2 - 0.001;
        }

        boolean holds(Collection<?> all, int dimension, double x, double y, double z) {
            if (all != this.all || all.size() != size || dimension != this.dimension || System.nanoTime() - since > LIFE_NS) return false;
            final double dx = x - this.x, dy = y - this.y, dz = z - this.z;
            return margin > 0 && dx * dx + dy * dy + dz * dz < margin * margin && (nearest == null || all.contains(nearest));
        }
    }
}
