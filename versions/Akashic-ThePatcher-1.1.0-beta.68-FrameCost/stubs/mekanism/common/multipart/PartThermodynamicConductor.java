package mekanism.common.multipart;

import codechicken.lib.colour.ColourRGBA;

/** Compile-time shape only; the mod supplies the class. */
public class PartThermodynamicConductor extends PartSidedPipe {
    public double temperature;

    public ColourRGBA getBaseColour() {
        return null;
    }
}
