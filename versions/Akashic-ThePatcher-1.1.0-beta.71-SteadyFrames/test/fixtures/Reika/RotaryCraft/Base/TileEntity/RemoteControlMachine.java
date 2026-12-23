package Reika.RotaryCraft.Base.TileEntity;

import net.minecraft.tileentity.TileEntity;

/** A machine that a screen can drive, down to its colors. */
public abstract class RemoteControlMachine extends TileEntity {
    public int[] colors = new int[3];
}
