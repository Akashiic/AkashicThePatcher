package net.minecraftforge.common.util;

/** Compile-time shape only; Forge supplies the class. */
public enum ForgeDirection {
    DOWN, UP, NORTH, SOUTH, WEST, EAST, UNKNOWN;

    public static final ForgeDirection[] VALID_DIRECTIONS = { DOWN, UP, NORTH, SOUTH, WEST, EAST };

    public ForgeDirection getOpposite() {
        return this;
    }
}
