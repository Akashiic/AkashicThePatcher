package net.minecraftforge.fluids;

import net.minecraft.nbt.NBTTagCompound;

public class FluidStack {
    public int amount;
    public NBTTagCompound tag;

    public native Fluid getFluid();

    public native FluidStack copy();
}
