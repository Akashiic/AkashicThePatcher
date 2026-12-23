package dev.ftb.mods.ftbchunks.client.map;

public class MapRegion {
    private final MapRegionTexture regionTexture = new MapRegionTexture(this);
    public int saves;

    public void touch() {}

    public MapRegionTexture regionTexture() {
        return regionTexture;
    }

    public void update(boolean save) {
        if (save) saves++;
        later(regionTexture::requestBake);
    }

    private static void later(Runnable work) {
        work.run();
    }
}
