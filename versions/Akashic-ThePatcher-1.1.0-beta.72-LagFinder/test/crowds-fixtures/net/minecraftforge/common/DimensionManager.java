package net.minecraftforge.common;

import net.minecraft.world.WorldServer;

public class DimensionManager {
    public static WorldServer world;

    public static WorldServer getWorld(int dimension) {
        return world;
    }
}
