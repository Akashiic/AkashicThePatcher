package com.akashic.thepatcher.module.dimensionswitch;

import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBufferByte;
import java.awt.image.IndexColorModel;
import java.awt.image.PixelInterleavedSampleModel;
import java.awt.image.WritableRaster;

/**
 * A picture whose blocks of pixels are read straight from its bytes, with the same result. Java converts each pixel
 * through its color model, about 25 to 60 ns each for the PNG files that ImageIO reads. Akashic Leveza (to reduce it) and
 * DragonAPI (to upload it) read whole textures this way the first time that they are drawn, so the 4096x4096 clouds of
 * ChromatiCraft's dimension froze the game for over a second. It shares the bytes and colors of the original. Only
 * pictures with 8 bits per channel, or 256 colors, are read this way.
 */
public final class ImagePixels extends BufferedImage {

    static final boolean ENABLED = DimensionSwitch.enabled("fastImageRead");

    private ImagePixels(BufferedImage image) {
        super(image.getColorModel(), image.getRaster(), image.isAlphaPremultiplied(), null);
    }

    /** From ReikaTextureHelper, on its way to be reduced and uploaded. */
    public static BufferedImage fast(BufferedImage image) {
        // ImageIO's pictures only: another class, or one that is a part of a bigger picture, stays as it is.
        return ENABLED && image != null && image.getClass() == BufferedImage.class && image.getRaster().getParent() == null
            ? new ImagePixels(image) : image;
    }

    @Override
    public int[] getRGB(int x, int y, int width, int height, int[] to, int offset, int scan) {
        final int[] pixels = to == null ? new int[offset + height * scan] : to;
        return direct(this, x, y, width, height, pixels, offset, scan) ? pixels
            : super.getRGB(x, y, width, height, to, offset, scan);
    }

    static boolean direct(BufferedImage image, int x, int y, int width, int height, int[] to, int offset, int scan) {
        final WritableRaster raster = image.getRaster();
        if (x < 0 || y < 0 || width <= 0 || height <= 0 || x + width > image.getWidth() || y + height > image.getHeight()
            || !(raster.getSampleModel() instanceof PixelInterleavedSampleModel)
            || !(raster.getDataBuffer() instanceof DataBufferByte) || raster.getDataBuffer().getNumBanks() != 1) {
            return false;
        }
        final ColorModel colors = image.getColorModel();
        final PixelInterleavedSampleModel layout = (PixelInterleavedSampleModel) raster.getSampleModel();
        final int[] bands = layout.getBandOffsets();
        final int[] palette;
        if (colors.getClass() == IndexColorModel.class && bands.length == 1 && colors.getPixelSize() == 8) {
            final IndexColorModel index = (IndexColorModel) colors;
            if (index.getMapSize() != 256) {
                return false;
            }
            palette = new int[256];
            index.getRGBs(palette);
        } else if (colors.getClass() == ComponentColorModel.class && colors.getColorSpace().isCS_sRGB()
            && !colors.isAlphaPremultiplied() && bands.length == (colors.hasAlpha() ? 4 : 3) && eightBits(colors)) {
            palette = null;
        } else {
            return false;
        }
        final byte[] bytes = ((DataBufferByte) raster.getDataBuffer()).getData();
        final int step = layout.getPixelStride();
        final int line = layout.getScanlineStride();
        final int start = raster.getDataBuffer().getOffset() + (y - raster.getSampleModelTranslateY()) * line
            + (x - raster.getSampleModelTranslateX()) * step;
        for (int row = 0; row < height; row++) {
            int from = start + row * line;
            final int first = offset + row * scan;
            if (palette != null) {
                from += bands[0];
                for (int i = first; i < first + width; i++, from += step) {
                    to[i] = palette[bytes[from] & 255];
                }
            } else {
                final int red = bands[0];
                final int green = bands[1];
                final int blue = bands[2];
                final int alpha = bands.length == 4 ? bands[3] : -1;
                for (int i = first; i < first + width; i++, from += step) {
                    to[i] = (alpha < 0 ? 255 : bytes[from + alpha] & 255) << 24 | (bytes[from + red] & 255) << 16
                        | (bytes[from + green] & 255) << 8 | bytes[from + blue] & 255;
                }
            }
        }
        return true;
    }

    private static boolean eightBits(ColorModel colors) {
        for (int bits : colors.getComponentSize()) {
            if (bits != 8) {
                return false;
            }
        }
        return true;
    }
}
