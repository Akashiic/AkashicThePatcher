package net.minecraftforge.fluids;

import net.minecraft.util.IIcon;

/** Compile-time shape only; Forge supplies the class. */
public class Fluid {
    public final int getLuminosity() {
        return 0;
    }

    public final boolean isGaseous() {
        return false;
    }

    public int getColor() {
        return 0;
    }

    public IIcon getIcon() {
        return null;
    }
}
