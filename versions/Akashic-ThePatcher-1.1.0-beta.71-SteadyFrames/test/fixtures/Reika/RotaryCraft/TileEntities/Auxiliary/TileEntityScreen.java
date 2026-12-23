package Reika.RotaryCraft.TileEntities.Auxiliary;

import java.util.HashMap;

import Reika.RotaryCraft.Base.TileEntity.RemoteControlMachine;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.world.World;

/** The search of RotaryCraft V33a, with a smaller range so that the gate can compare many places. */
public class TileEntityScreen extends TileEntityHopper {

    public static int range = 64;

    public final ItemStack[] inv = new ItemStack[3];
    public int clicks;
    private final HashMap<int[], int[]> cameras = new HashMap<>();

    @Override
    public ItemStack func_70301_a(int slot) {
        return inv[slot];
    }

    public void activate(EntityPlayer player) {
        clicks++;
    }

    private int[] getCameraFromColors(World world) {
        final int[] pos = {field_145851_c, field_145848_d, field_145849_e};
        final int[] colors = {inv[0].func_77960_j(), inv[1].func_77960_j(), inv[2].func_77960_j()};
        return !cameras.containsKey(colors) && !searchForMatchingCamera(world, colors) ? pos : cameras.get(colors);
    }

    /** What the mod answers without the edit: null when there is no camera. */
    public int[] slow(World world) {
        cameras.clear();
        final int[] colors = {inv[0].func_77960_j(), inv[1].func_77960_j(), inv[2].func_77960_j()};
        return searchForMatchingCamera(world, colors) ? cameras.get(colors) : null;
    }

    public int[] camera(World world) {
        return getCameraFromColors(world);
    }

    private boolean searchForMatchingCamera(World world, int[] colors) {
        for (int i = -range; i <= range; i++) {
            for (int j = -range; j <= range; j++) {
                for (int k = -range; k <= range; k++) {
                    final TileEntity te = world.func_147438_o(field_145851_c + i, field_145848_d + j, field_145849_e + k);
                    if (te instanceof RemoteControlMachine) {
                        final RemoteControlMachine cc = (RemoteControlMachine) te;
                        if (cc.colors[0] == colors[0] && cc.colors[1] == colors[1] && cc.colors[2] == colors[2]) {
                            cameras.put(colors, new int[] {cc.field_145851_c, cc.field_145848_d, cc.field_145849_e});
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
}
