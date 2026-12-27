package com.gildedgames.the_aether.world;

import net.minecraft.world.World;

public class AetherData {
    public static final AetherData DATA = new AetherData();
    public boolean day, cycle;

    public static AetherData getInstance(World world) {
        return DATA;
    }

    public boolean isEternalDay() {
        return day;
    }

    public boolean isShouldCycleCatchup() {
        return cycle;
    }
}
