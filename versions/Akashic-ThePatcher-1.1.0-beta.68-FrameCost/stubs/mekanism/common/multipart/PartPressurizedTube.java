package mekanism.common.multipart;

import mekanism.api.gas.GasNetwork;

/** Compile-time shape only; the mod supplies the class. */
public class PartPressurizedTube extends PartTransmitter<Object, GasNetwork> {
    public float currentScale;
}
