package net.minecraftforge.fluids;

import net.minecraft.nbt.NBTTagCompound;

public class FluidStack {
    public int amount;
    public NBTTagCompound tag;
    private final Fluid fluid;

    public FluidStack(Fluid fluid, int amount) {
        this.fluid = fluid;
        this.amount = amount;
    }

    public Fluid getFluid() {
        return fluid;
    }

    public FluidStack copy() {
        final FluidStack copy = new FluidStack(fluid, amount);
        copy.tag = tag;
        return copy;
    }
}
