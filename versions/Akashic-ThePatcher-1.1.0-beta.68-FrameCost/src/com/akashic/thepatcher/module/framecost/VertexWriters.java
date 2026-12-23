package com.akashic.thepatcher.module.framecost;

import java.util.Arrays;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizon.gtnhlib.bytebuf.MemoryUtilities;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.VertexFormat;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.VertexFormatElement;

/**
 * GTNHLib turns the integers of every Tessellator draw into a vertex buffer with one interface call per attribute, per
 * vertex, that the JIT can not resolve (five kinds of attribute meet in the same instruction). All those attributes only
 * copy integers to another place, so the order of the copy is read once per format, from the attributes themselves, and
 * the vertices are copied in one plain loop.
 */
public final class VertexWriters {

    public static final String DISABLE = "akashic.vertexWriters.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final int RAW = 8;
    /** Position, color, texture, light, normal: what Angelica uses for nearly everything. */
    private static final int[] FULL = { 0, 1, 2, 5, 3, 4, 7, 6 };
    private static final int[] UNKNOWN = new int[0];

    /** A format and its order; the fields are final, so any thread sees them whole. */
    private static final class Known {
        final VertexFormat format;
        final int[] order;

        Known(VertexFormat format, int[] order) {
            this.format = format;
            this.order = order;
        }
    }

    /** By the flags of the format. A second format with the same flags, from a mod, keeps the original loop. */
    private static final Known[] KNOWN = new Known[32];

    private VertexWriters() {}

    /**
     * Called first thing by VertexFormat.writeToBuffer0.
     *
     * @return the address after the last vertex, or 0 when the original loop has to run
     */
    public static long write(VertexFormat format, long pointer, int[] data, int size) {
        if (!enabled || size <= 0 || size > data.length) return 0;
        final int slot = format.getVertexFlags() & 31;
        Known known = KNOWN[slot];
        if (known == null) known = learn(format, slot);
        final int[] order = known.order;
        if (known.format != format || order.length == 0) return 0;
        // The original loop starts a vertex at each multiple of 8 below the size.
        final int end = size + RAW - 1 & -RAW;
        if (end > data.length) return 0;
        if (order == FULL) return full(pointer, data, end);
        final int bytes = order.length * 4;
        for (int i = 0; i < end; i += RAW, pointer += bytes) {
            for (int k = 0; k < order.length; k++) {
                MemoryUtilities.memPutInt(pointer + k * 4L, data[i + order[k]]);
            }
        }
        return pointer;
    }

    private static long full(long pointer, int[] data, int end) {
        for (int i = 0; i < end; i += RAW, pointer += 32) {
            MemoryUtilities.memPutInt(pointer, data[i]);
            MemoryUtilities.memPutInt(pointer + 4, data[i + 1]);
            MemoryUtilities.memPutInt(pointer + 8, data[i + 2]);
            MemoryUtilities.memPutInt(pointer + 12, data[i + 5]);
            MemoryUtilities.memPutInt(pointer + 16, data[i + 3]);
            MemoryUtilities.memPutInt(pointer + 20, data[i + 4]);
            MemoryUtilities.memPutInt(pointer + 24, data[i + 7]);
            MemoryUtilities.memPutInt(pointer + 28, data[i + 6]);
        }
        return pointer;
    }

    private static synchronized Known learn(VertexFormat format, int slot) {
        if (KNOWN[slot] != null) return KNOWN[slot];
        int[] order = UNKNOWN;
        try {
            order = order(format);
        } catch (RuntimeException e) {
            BundleLog.warn("Vertex format left to the original loop: " + e);
        }
        return KNOWN[slot] = new Known(format, Arrays.equals(order, FULL) ? FULL : order);
    }

    /** Which integer goes where, found by writing one vertex of known integers. Package-private for the gate. */
    static int[] order(VertexFormat format) {
        final int[] probe = new int[RAW * 2];
        for (int i = 0; i < probe.length; i++) probe[i] = 0x5A000000 | i;
        final int size = format.getVertexSize();
        if (size <= 0 || size > 64 || size % 4 != 0) return UNKNOWN;
        final long memory = MemoryUtilities.nmemAlloc(256);
        try {
            for (int i = 0; i < 64; i++) MemoryUtilities.memPutInt(memory + i * 4L, 0);
            long at = memory;
            // The second vertex, to see that the attributes follow the index.
            for (VertexFormatElement element : format.elementsArray) {
                at += element.getWriter().writeAttribute(at, probe, RAW);
                if (at - memory > size) return UNKNOWN;
            }
            if (at - memory != size) return UNKNOWN;
            final int[] order = new int[size / 4];
            for (int i = 0; i < order.length; i++) {
                final int from = MemoryUtilities.memGetInt(memory + i * 4L) - (0x5A000000 | RAW);
                if (from < 0 || from >= RAW) return UNKNOWN;
                order[i] = from;
            }
            return order;
        } finally {
            MemoryUtilities.nmemFree(memory);
        }
    }
}
