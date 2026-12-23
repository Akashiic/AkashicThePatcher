package Reika.DragonAPI.IO;

import java.awt.image.BufferedImage;

/** Keeps the picture that it gets. */
public class ReikaTextureBinder {
    public BufferedImage got;

    public int allocateAndSetupTexture(BufferedImage image) {
        got = image;
        return 1;
    }
}
