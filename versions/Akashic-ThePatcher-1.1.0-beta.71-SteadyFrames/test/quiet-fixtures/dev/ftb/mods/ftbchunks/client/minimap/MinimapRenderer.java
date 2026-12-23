package dev.ftb.mods.ftbchunks.client.minimap;

public class MinimapRenderer {
    public int asked;

    public void requestTextureRefresh() {
        asked++;
    }
}
