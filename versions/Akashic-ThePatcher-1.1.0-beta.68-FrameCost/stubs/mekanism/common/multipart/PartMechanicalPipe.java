package mekanism.common.multipart;

import mekanism.common.FluidNetwork;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;

/** Compile-time shape only; the mod supplies the class. */
public class PartMechanicalPipe extends PartTransmitter<Object, FluidNetwork> {
    public float currentScale;
    public FluidTank buffer;

    public FluidStack getBuffer() {
        return null;
    }
}
