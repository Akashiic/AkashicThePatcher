package org.embeddedt.archaicfix.lighting.world.lighting;

import net.minecraft.world.World;

/** The call ArchaicFix makes for each block whose light changed. */
public class LightingEngine {
    private final World world;

    public LightingEngine(World world) {
        this.world = world;
    }

    public void run(int[] blocks) {
        processLightUpdatesForTypeInner(blocks);
    }

    private void processLightUpdatesForTypeInner(int[] blocks) {
        for (int i = 0; i < blocks.length; i += 3) {
            world.func_147479_m(blocks[i], blocks[i + 1], blocks[i + 2]);
        }
    }
}
