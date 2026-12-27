package com.gildedgames.the_aether.world;

import net.minecraft.world.WorldProvider;

public class AetherWorldProvider extends WorldProvider {
    private boolean day, cycle;

    public boolean getIsEternalDay() {
        return day;
    }

    public void setIsEternalDay(boolean day) {
        this.day = day;
    }

    public boolean getShouldCycleCatchup() {
        return cycle;
    }

    public void setShouldCycleCatchup(boolean cycle) {
        this.cycle = cycle;
    }
}
