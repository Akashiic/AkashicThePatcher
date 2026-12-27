package thaumcraft.client.lib;

import truetyper.FontLoader;
import truetyper.TrueTypeFont;

public class RenderEventHandler {

    TrueTypeFont font;
    public int overlays;

    public void renderOverlay() {
        if (font == null) font = FontLoader.loadSystemFont("Arial", 12.0F, true);
        overlays++;
    }
}
