package com.akashic.thepatcher.module.steady;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.image.SinglePixelPackedSampleModel;
import java.awt.image.WritableRaster;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;

/**
 * The pictures of JourneyMap's regions, on their way to the graphics card. JourneyMap copies each one twice (512 x 512
 * pixels, or 16 x 16 for a chunk that changed), writes it byte by byte and asks for new memory outside the heap each
 * time, on the game's thread. This reads the picture where it is, a row at a time, into memory that is used again.
 */
public final class MapPictures {

    private static final class Memory {
        ByteBuffer bytes = ByteBuffer.allocateDirect(512 * 512 * 4).order(ByteOrder.nativeOrder());
        int[] row = new int[512];
    }

    /** One for each thread that asks; the game's is the only one so far. */
    private static final ThreadLocal<Memory> MEMORY = new ThreadLocal<Memory>() {
        @Override
        protected Memory initialValue() {
            return new Memory();
        }
    };

    private MapPictures() {}

    /**
     * The picture as red, green, blue and alpha bytes, valid until the next call on this thread. Null for a kind of
     * picture that is not made of whole pixels, which JourneyMap then converts itself.
     */
    public static ByteBuffer rgba(BufferedImage image) {
        final boolean alpha = image.getType() == BufferedImage.TYPE_INT_ARGB;
        if (!alpha && image.getType() != BufferedImage.TYPE_INT_RGB || ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN) return null;
        final WritableRaster raster = image.getRaster();
        if (!(raster.getDataBuffer() instanceof DataBufferInt) || !(raster.getSampleModel() instanceof SinglePixelPackedSampleModel)) return null;
        final int width = image.getWidth(), height = image.getHeight();
        final int stride = ((SinglePixelPackedSampleModel) raster.getSampleModel()).getScanlineStride();
        final DataBufferInt data = (DataBufferInt) raster.getDataBuffer();
        final int[] pixels = data.getData();
        int from = data.getOffset() + (raster.getMinX() - raster.getSampleModelTranslateX())
            + (raster.getMinY() - raster.getSampleModelTranslateY()) * stride;

        final Memory memory = MEMORY.get();
        if (memory.bytes.capacity() < width * height * 4) {
            memory.bytes = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder());
        }
        if (memory.row.length < width) memory.row = new int[width];
        final int[] row = memory.row;
        final ByteBuffer bytes = memory.bytes;
        bytes.clear();
        final IntBuffer out = bytes.asIntBuffer();
        final int opaque = alpha ? 0 : 0xFF000000;
        for (int y = 0; y < height; y++, from += stride) {
            for (int x = 0; x < width; x++) {
                final int argb = pixels[from + x] | opaque;
                row[x] = argb & 0xFF00FF00 | argb >>> 16 & 0xFF | (argb & 0xFF) << 16;
            }
            out.put(row, 0, width);
        }
        bytes.limit(width * height * 4);
        return bytes;
    }
}
