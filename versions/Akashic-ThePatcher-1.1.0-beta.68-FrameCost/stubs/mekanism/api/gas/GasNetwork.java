package mekanism.api.gas;

import mekanism.api.transmitters.DynamicNetwork;

/** Compile-time shape only; the mod supplies the class. */
public class GasNetwork extends DynamicNetwork<Object, GasNetwork> {
    public float gasScale;
    public Gas refGas;
}
