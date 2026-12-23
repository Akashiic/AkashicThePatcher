package dev.ftb.mods.ftbchunks.client;

import dev.ftb.mods.ftbchunks.client.minimap.MinimapRenderer;

public class FTBChunksClient {
    public static final FTBChunksClient INSTANCE = new FTBChunksClient();
    private final MinimapRenderer minimap = new MinimapRenderer();

    public MinimapRenderer getMinimapRenderer() {
        return minimap;
    }
}
