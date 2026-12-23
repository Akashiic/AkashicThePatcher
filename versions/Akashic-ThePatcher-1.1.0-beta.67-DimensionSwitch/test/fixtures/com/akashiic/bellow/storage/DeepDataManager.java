package com.akashiic.bellow.storage;

/** The shape of the method that beta.67 edits. */
public final class DeepDataManager {
    private static void createTileEntities(net.minecraft.world.chunk.storage.ExtendedBlockStorage[] sections, int mask) {
        for (int slot = 0; slot < sections.length; slot++) {
            net.minecraft.world.chunk.storage.ExtendedBlockStorage section = sections[slot];
            if ((mask & 1 << slot) != 0 && section != null) {
                section.func_76672_e();
            }
        }
    }
}
