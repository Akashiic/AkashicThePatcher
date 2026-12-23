package Reika.ChromatiCraft.Auxiliary.Render;

import Reika.ChromatiCraft.Registry.CrystalElement;
import Reika.ChromatiCraft.World.IWG.PylonGenerator;
import net.minecraft.world.World;

/** The only line of ChromatiCraft's renderPylonAura that matters here. */
public class FullScreenOverlayRenderer {
    public PylonGenerator.PylonEntry found;

    public void renderPylonAura(World world, double x, double y, double z, CrystalElement color) {
        found = PylonGenerator.instance.getNearestPylonSpawn(world, x, y, z, color);
    }
}
