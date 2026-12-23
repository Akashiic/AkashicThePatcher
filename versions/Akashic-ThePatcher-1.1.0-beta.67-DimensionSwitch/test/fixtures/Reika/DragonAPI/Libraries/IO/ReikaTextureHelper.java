package Reika.DragonAPI.Libraries.IO;

import Reika.DragonAPI.IO.ReikaTextureBinder;
import java.awt.image.BufferedImage;

/** The shape of the call that beta.67 edits. */
public class ReikaTextureHelper {
    public static BufferedImage bind(BufferedImage image) {
        ReikaTextureBinder binder = new ReikaTextureBinder();
        binder.allocateAndSetupTexture(image);
        return binder.got;
    }

    static int bindAgain(ReikaTextureBinder binder, BufferedImage image) {
        return binder.allocateAndSetupTexture(image);
    }
}
