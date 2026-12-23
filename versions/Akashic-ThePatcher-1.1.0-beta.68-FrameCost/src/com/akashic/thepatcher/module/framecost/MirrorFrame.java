package com.akashic.thepatcher.module.framecost;

import java.util.Arrays;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;

import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

/**
 * The gold frame of the Witching Gadgets mirror is made of small cubes, with a color for each: 1,056 draws per mirror,
 * per frame, always with the same vertices. The first pass of the original loop is noted down here and becomes one
 * buffer; later frames draw it and the loop has no rows to go through. Without buffers each cube is one draw, not six.
 */
public final class MirrorFrame {

    public static final String DISABLE = "akashic.mirrorFrame.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final int BLOCK = 11;

    private static IVertexArrayObject mesh;
    private static double[] blocks;
    private static int count;
    private static double red;
    private static double green;
    private static double blue;
    private static boolean failed;
    private static boolean drawn;

    private MirrorFrame() {}

    /** Before the loop. */
    public static void begin() {
        blocks = null;
        drawn = false;
        if (!enabled || failed || !GpuMesh.usable()) return;
        if (mesh == null) {
            blocks = new double[176 * BLOCK];
            count = 0;
            return;
        }
        draw();
        drawn = true;
    }

    /** Rows of the loop. */
    public static int rows(int length) {
        return drawn ? 0 : length;
    }

    /** GL11.glColor3d in the loop. */
    public static void color(double r, double g, double b) {
        red = r;
        green = g;
        blue = b;
        if (blocks == null) GL11.glColor3d(r, g, b);
    }

    /** ClientUtilities.renderPixelBlock in the loop. */
    public static void block(Tessellator tessellator, double x, double y, double z, double length, double uMin,
        double vMin, double uMax, double vMax) {
        if (blocks == null) {
            tessellator.func_78382_b();
            cube(tessellator, x, y, z, length, uMin, vMin, uMax, vMax);
            tessellator.func_78381_a();
            return;
        }
        if (count == blocks.length) blocks = Arrays.copyOf(blocks, count * 2);
        final double[] to = blocks;
        int i = count;
        to[i++] = x;
        to[i++] = y;
        to[i++] = z;
        to[i++] = length;
        to[i++] = uMin;
        to[i++] = vMin;
        to[i++] = uMax;
        to[i++] = vMax;
        to[i++] = red;
        to[i++] = green;
        to[i++] = blue;
        count = i;
    }

    /** After the loop, when it ran. */
    public static void end() {
        if (blocks == null) return;
        final double[] from = blocks;
        blocks = null;
        if (count == 0) return;
        try {
            mesh = GpuMesh.build(new GpuMesh.Shape() {
                @Override
                public void write(Tessellator tessellator) {
                    MirrorFrame.write(tessellator, from, count);
                }
            });
            draw();
        } catch (RuntimeException e) {
            failed = true;
            BundleLog.warn("Mirror frame drawn as before: " + e);
        }
    }

    private static void draw() {
        mesh.render();
        // What the last step of the loop leaves behind.
        GL11.glColor3d(1, 1, 1);
    }

    private static void write(Tessellator to, double[] from, int size) {
        to.func_78382_b();
        for (int i = 0; i < size; i += BLOCK) {
            to.func_78376_a(level(from[i + 8]), level(from[i + 9]), level(from[i + 10]));
            cube(to, from[i], from[i + 1], from[i + 2], from[i + 3], from[i + 4], from[i + 5], from[i + 6], from[i + 7]);
        }
    }

    private static int level(double color) {
        return (int) Math.round(color * 255);
    }

    /** The vertices of ClientUtilities.renderPixelBlock. */
    private static void cube(Tessellator to, double x, double y, double z, double length, double u0, double v0, double u1,
        double v1) {
        final double x0 = x * length;
        final double x1 = (x + 1) * length;
        final double y0 = y * length;
        final double y1 = (y + 1) * length;
        final double z0 = z * length;
        final double z1 = (z + 1) * length;
        to.func_78374_a(x0, y0, z0, u0, v0);
        to.func_78374_a(x1, y0, z0, u1, v0);
        to.func_78374_a(x1, y0, z1, u1, v1);
        to.func_78374_a(x0, y0, z1, u0, v1);

        to.func_78374_a(x0, y1, z0, u0, v0);
        to.func_78374_a(x0, y1, z1, u0, v1);
        to.func_78374_a(x1, y1, z1, u1, v1);
        to.func_78374_a(x1, y1, z0, u1, v0);

        to.func_78374_a(x0, y0, z0, u0, v0);
        to.func_78374_a(x0, y1, z0, u0, v1);
        to.func_78374_a(x1, y1, z0, u1, v1);
        to.func_78374_a(x1, y0, z0, u1, v0);

        to.func_78374_a(x0, y0, z1, u0, v0);
        to.func_78374_a(x1, y0, z1, u1, v0);
        to.func_78374_a(x1, y1, z1, u1, v1);
        to.func_78374_a(x0, y1, z1, u0, v1);

        to.func_78374_a(x0, y0, z0, u0, v0);
        to.func_78374_a(x0, y0, z1, u1, v0);
        to.func_78374_a(x0, y1, z1, u1, v1);
        to.func_78374_a(x0, y1, z0, u0, v1);

        to.func_78374_a(x1, y0, z0, u0, v0);
        to.func_78374_a(x1, y1, z0, u0, v1);
        to.func_78374_a(x1, y1, z1, u1, v1);
        to.func_78374_a(x1, y0, z1, u1, v0);
    }
}
