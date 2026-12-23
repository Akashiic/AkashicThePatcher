package dev.ftb.mods.ftbchunks.client.map;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;

public final class BlockKeys {
    public static final ResourceLocation AIR = new ResourceLocation("minecraft", "air@0");
    public static final Map<Block, String> registry = new HashMap<>();
    public static int asked;

    public static ResourceLocation of(Block block, int meta) {
        if (block == null) return AIR;
        asked++;
        final String name = registry.get(block);
        if (name == null) return AIR;
        final int colon = name.indexOf(':');
        return new ResourceLocation(colon < 0 ? "minecraft" : name.substring(0, colon), name.substring(colon + 1) + "@" + (meta & 15));
    }
}
