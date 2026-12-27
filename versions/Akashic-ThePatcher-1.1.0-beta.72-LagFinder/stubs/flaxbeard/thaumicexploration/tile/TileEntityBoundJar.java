package flaxbeard.thaumicexploration.tile;

import net.minecraft.tileentity.TileEntity;

import thaumcraft.api.aspects.Aspect;

public class TileEntityBoundJar extends TileEntity {
    public int accessTicks, colour, amount;
    public Aspect aspect;
    public String networkName;

    public int getSealColor() {
        return colour;
    }
}
