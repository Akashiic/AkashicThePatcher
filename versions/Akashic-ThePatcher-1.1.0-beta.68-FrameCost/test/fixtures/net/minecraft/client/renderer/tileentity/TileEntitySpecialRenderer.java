package net.minecraft.client.renderer.tileentity;

import com.gtnewhorizons.angelica.mixins.interfaces.IBatchEligibility;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;

/** With the field that Angelica adds. */
public abstract class TileEntitySpecialRenderer implements IBatchEligibility {
    private byte state;

    public abstract void func_147500_a(TileEntity tile, double x, double y, double z, float partialTicks);

    protected void func_147499_a(ResourceLocation texture) {}

    @Override
    public byte angelica$batchState() {
        return state;
    }

    @Override
    public void angelica$setBatchState(byte state) {
        this.state = state;
    }
}
