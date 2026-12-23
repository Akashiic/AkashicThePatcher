package am2.utility;

import java.util.ArrayList;

import am2.blocks.tileentities.TileEntityAstralBarrier;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** The search of Ars Magica 2, without the keys and the power of a barrier. */
public class DimensionUtilities {

    public static int searches;

    public static TileEntityAstralBarrier GetBlockingAstralBarrier(World world, int x, int y, int z, ArrayList<Long> keys) {
        searches++;
        for (int i = -20; i <= 20; i++) {
            for (int j = -20; j <= 20; j++) {
                for (int k = -20; k <= 20; k++) {
                    final TileEntity te = world.func_147438_o(x + i, y + j, z + k);
                    if (te instanceof TileEntityAstralBarrier) return (TileEntityAstralBarrier) te;
                }
            }
        }
        return null;
    }
}
