package mekanism.common;

import mekanism.api.transmitters.DynamicNetwork;
import net.minecraftforge.fluids.Fluid;

/** Compile-time shape only; the mod supplies the class. */
public class FluidNetwork extends DynamicNetwork<Object, FluidNetwork> {
    public float fluidScale;
    public Fluid refFluid;
}
