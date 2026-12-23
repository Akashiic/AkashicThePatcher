package journeymap.client.texture;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;

/** How JourneyMap 6.0.2 turns a picture into bytes. */
public class RegionTexture {

    public static boolean own;

    public static ByteBuffer bytes(BufferedImage image) {
        own = false;
        return toRgbaBuffer(image);
    }

    static ByteBuffer toRgbaBuffer(BufferedImage image) {
        own = true;
        int w = image.getWidth();
        int h = image.getHeight();
        int[] pixels = image.getRGB(0, 0, w, h, null, 0, w);
        ByteBuffer buffer = ByteBuffer.allocateDirect(w * h * 4);
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            buffer.put((byte) (pixel >> 16 & 0xFF));
            buffer.put((byte) (pixel >> 8 & 0xFF));
            buffer.put((byte) (pixel & 0xFF));
            buffer.put((byte) (pixel >> 24 & 0xFF));
        }
        buffer.flip();
        return buffer;
    }
}
