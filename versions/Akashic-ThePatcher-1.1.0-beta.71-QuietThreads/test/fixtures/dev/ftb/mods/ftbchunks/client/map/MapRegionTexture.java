package dev.ftb.mods.ftbchunks.client.map;

import dev.ftb.mods.ftbchunks.client.FTBChunksClient;

/** Same calls as the class of FTB Chunks. A drawing ends when the test says so. */
public class MapRegionTexture {
    private final MapRegion region;
    private boolean baking;
    private boolean bakeRequested;
    private String texture;
    public int drawings;

    public MapRegionTexture(MapRegion region) {
        this.region = region;
    }

    public String getTextureID() {
        if (!isBaking() && texture == null) {
            requestBake();
            return null;
        } else if (texture == null) {
            return null;
        } else {
            region.touch();
            return "id";
        }
    }

    public void requestBake() {
        bakeRequested = true;
        bakeIfNeeded();
    }

    private void bakeIfNeeded() {
        if (bakeRequested && !baking) {
            bakeRequested = false;
            baking = true;
            drawings++;
        }
    }

    public void finish() {
        texture = "drawing " + drawings;
        FTBChunksClient.INSTANCE.getMinimapRenderer().requestTextureRefresh();
        baking = false;
        bakeIfNeeded();
    }

    public boolean isBaking() {
        return baking;
    }

    public String bakedTexture() {
        if (texture != null) region.touch();
        return texture;
    }
}
