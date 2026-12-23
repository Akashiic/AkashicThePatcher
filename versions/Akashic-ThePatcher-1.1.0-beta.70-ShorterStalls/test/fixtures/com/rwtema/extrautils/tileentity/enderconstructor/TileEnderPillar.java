package com.rwtema.extrautils.tileentity.enderconstructor;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** The search of Extra Utilities 1.2.12, counted. */
public class TileEnderPillar extends TileEntity {
    public boolean init;
    public int searches, metadata;

    public TileEnderPillar(World world) {
        this.field_145850_b = world;
    }

    public void getNearbyTiles() {
        this.init = true;
        for (int i = 0; i < 1; i++) searches++;
    }

    @Override
    public int func_145832_p() {
        return metadata;
    }
}
