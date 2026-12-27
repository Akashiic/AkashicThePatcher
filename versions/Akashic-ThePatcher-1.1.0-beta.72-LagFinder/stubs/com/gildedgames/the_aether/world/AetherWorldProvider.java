package com.gildedgames.the_aether.world;

import net.minecraft.world.WorldProvider;

public abstract class AetherWorldProvider extends WorldProvider {
    public boolean getIsEternalDay() {
        return false;
    }

    public boolean getShouldCycleCatchup() {
        return false;
    }
}
