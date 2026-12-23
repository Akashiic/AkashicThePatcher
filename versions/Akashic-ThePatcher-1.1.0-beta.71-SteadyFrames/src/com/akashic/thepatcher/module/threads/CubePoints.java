package com.akashic.thepatcher.module.threads;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import com.akashic.thepatcher.module.framecost.CubeFaces;
import com.akashic.thepatcher.util.BundleLog;

import Reika.DragonAPI.Instantiable.Data.Immutable.DecimalPosition;
import Reika.DragonAPI.Instantiable.Effects.TruncatedCube;
import net.minecraft.client.renderer.Tessellator;
import net.minecraftforge.common.util.ForgeDirection;

import org.lwjgl.opengl.GL11;

/**
 * The small cubes around the altars and crystals of ChromatiCraft, as CubeFaces of beta.68 draws them, one draw for the faces and one
 * for the lines, but without the 60 to 160 objects that DragonAPI makes for the corners of each cube, on each frame.
 *
 * Every number of a corner is the middle of the cube, or that with one of its two sizes added or taken away. Which one it is comes
 * from the lists of DragonAPI for a cube of sizes 1 and 2 around 0, once; after that a corner is three sums.
 */
public final class CubePoints {

    /** x, y, z of each point: 2 and -2 for the size of the cube, 1 and -1 for that of the cut, 0 for the middle. */
    private static final byte[] TRIANGLES, LINES;
    private static final Field FIXED;

    static {
        byte[] triangles = null, lines = null;
        Field fixed = null;
        try {
            fixed = TruncatedCube.class.getDeclaredField("corners");
            fixed.setAccessible(true);
            final TruncatedCube cube = new TruncatedCube(1, 2);
            final Points faces = new Points(), edges = new Points();
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                final List<DecimalPosition> fan = cube.getFaceVertices(side, true, 0, 0, 0);
                for (int i = 2; i < fan.size(); i++) {
                    faces.add(fan.get(0));
                    faces.add(fan.get(i - 1));
                    faces.add(fan.get(i));
                }
                edges.loop(cube.getFaceVertices(side, false, 0, 0, 0));
            }
            for (List<DecimalPosition> corner : cube.getCornerVertices(0, 0, 0)) {
                for (DecimalPosition point : corner) faces.add(point);
                edges.loop(corner);
            }
            triangles = faces.all();
            lines = edges.all();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            triangles = null;
            BundleLog.error("Quiet threads: the cubes of ChromatiCraft are drawn as before.", error);
        }
        TRIANGLES = triangles;
        LINES = lines;
        FIXED = fixed;
    }

    private static final class Points {
        private byte[] list = new byte[1024];
        private int size;

        void add(DecimalPosition point) {
            if (size + 3 > list.length) list = Arrays.copyOf(list, size * 2);
            list[size++] = code(point.xCoord);
            list[size++] = code(point.yCoord);
            list[size++] = code(point.zCoord);
        }

        /** The lines of a GL_LINE_LOOP, without the empty one when the first point is there again at the end. */
        void loop(List<DecimalPosition> points) {
            DecimalPosition last = points.get(points.size() - 1);
            for (DecimalPosition point : points) {
                if (point.xCoord != last.xCoord || point.yCoord != last.yCoord || point.zCoord != last.zCoord) {
                    add(last);
                    add(point);
                }
                last = point;
            }
        }

        private static byte code(double at) {
            final byte code = (byte) at;
            if (code != at || code < -2 || code > 2) throw new IllegalStateException("another shape: " + at);
            return code;
        }

        byte[] all() {
            return Arrays.copyOf(list, size);
        }
    }

    private CubePoints() {}

    /** TruncatedCube.render; false when the code that was there has to draw it. */
    public static boolean draw(TruncatedCube cube, double x, double y, double z, int color, int lines, boolean outline, float distance) {
        if (TRIANGLES == null || !CubeFaces.enabled) return false;
        try {
            // A cube with points of its own, made with cache(...).
            if (FIXED.get(cube) != null) return false;
        } catch (IllegalAccessException impossible) {
            return false;
        }
        final double main = cube.mainSize, cut = cube.cutSize;
        draw(GL11.GL_TRIANGLES, color, TRIANGLES, x, y, z, main, cut);
        if (!outline) return true;
        final float width = GL11.glGetFloat(GL11.GL_LINE_WIDTH);
        GL11.glLineWidth(Math.max(0.125F, 2.0F - 0.0625F * distance));
        draw(GL11.GL_LINES, lines, LINES, x, y, z, main, cut);
        GL11.glLineWidth(width);
        return true;
    }

    private static void draw(int mode, int color, byte[] points, double x, double y, double z, double main, double cut) {
        final Tessellator out = Tessellator.field_78398_a;
        out.func_78371_b(mode);
        out.func_78384_a(color & 0xFFFFFF, color >>> 24);
        out.func_78380_c(240);
        for (int i = 0; i < points.length; i += 3) {
            out.func_78377_a(at(x, points[i], main, cut), at(y, points[i + 1], main, cut), at(z, points[i + 2], main, cut));
        }
        out.func_78381_a();
    }

    private static double at(double middle, byte code, double main, double cut) {
        switch (code) {
            case 2:
                return middle + main;
            case 1:
                return middle + cut;
            case -1:
                return middle - cut;
            case -2:
                return middle - main;
            default:
                return middle;
        }
    }
}
