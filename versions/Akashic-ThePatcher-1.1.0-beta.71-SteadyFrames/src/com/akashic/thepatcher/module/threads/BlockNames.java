package com.akashic.thepatcher.module.threads;

import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;

/** The names FTB Chunks gives to blocks: it put each one together again, from six texts, for every column of the map. */
public final class BlockNames {

    private static final ConcurrentHashMap<Block, ResourceLocation[]> NAMES = new ConcurrentHashMap<>();

    private BlockNames() {}

    /** null when it was not asked for yet. */
    public static ResourceLocation find(Block block, int meta) {
        if (block == null) return null;
        final ResourceLocation[] names = NAMES.get(block);
        return names == null ? null : names[meta & 15];
    }

    public static ResourceLocation keep(ResourceLocation name, Block block, int meta) {
        ResourceLocation[] names = NAMES.get(block);
        if (names == null) {
            final ResourceLocation[] mine = new ResourceLocation[16], other = NAMES.putIfAbsent(block, mine);
            names = other == null ? mine : other;
        }
        names[meta & 15] = name;
        return name;
    }
}
