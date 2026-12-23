package br.com.redeakashic.leveza;

import java.awt.image.BufferedImage;

/** The shape of the methods that beta.67 edits. */
public final class ImageScaler {
    public static int[] read(BufferedImage image, int top) {
        int[] pixels = new int[image.getWidth() * (image.getHeight() - top)];
        image.getRGB(0, top, image.getWidth(), image.getHeight() - top, pixels, 0, image.getWidth());
        return pixels;
    }

    static void animation(BufferedImage image, int[] pixels) {
        image.getRGB(0, 0, image.getWidth(), 1, pixels, 0, image.getWidth());
    }
}
