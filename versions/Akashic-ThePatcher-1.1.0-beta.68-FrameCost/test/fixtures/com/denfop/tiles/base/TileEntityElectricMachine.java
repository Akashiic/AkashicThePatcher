package com.denfop.tiles.base;

import net.minecraft.tileentity.TileEntity;

public class TileEntityElectricMachine extends TileEntity {
    public int ticks;

    public void updateEntityServer() {
        ticks++;
    }
}
