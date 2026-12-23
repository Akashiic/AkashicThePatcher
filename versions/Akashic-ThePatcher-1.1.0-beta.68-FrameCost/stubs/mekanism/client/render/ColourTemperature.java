package mekanism.client.render;

import codechicken.lib.colour.ColourRGBA;

/** Compile-time shape only; the mod supplies the class. */
public class ColourTemperature extends ColourRGBA {
    public ColourTemperature() {
        super(0, 0, 0, 0);
    }

    public static ColourTemperature fromTemperature(double temperature, ColourRGBA base) {
        return null;
    }
}
