package org.lwjgl.opengl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Notes down what would be drawn: each vertex with the place and the color it ends up with. */
public final class GL11 {
    /** One vertex: x, y, z, u, v, then red, green, blue, then its normal. */
    public static final List<double[]> drawn = new ArrayList<>();
    public static int draws;
    public static double[] color = { 1, 1, 1 };
    /** Three lines of four. */
    private static double[] matrix = { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0 };
    private static final List<double[]> stack = new ArrayList<>();
    private static final Map<Integer, List<double[]>> lists = new HashMap<>();
    private static List<double[]> recording;

    public static void glColor3d(double red, double green, double blue) {
        color = new double[] { red, green, blue };
    }

    /** Vertices without a color of their own take the current one. */
    public static void draw(List<double[]> vertices) {
        if (recording != null) {
            recording.addAll(vertices);
            return;
        }
        draws++;
        for (double[] at : vertices) {
            final double[] own = at.length > 5 && at[5] >= 0 ? new double[] { at[5], at[6], at[7] } : color;
            final double[] place = moved(at[0], at[1], at[2], 1);
            final double[] normal = at.length > 8 ? moved(at[8], at[9], at[10], 0) : new double[3];
            drawn.add(new double[] { place[0], place[1], place[2], at[3], at[4], own[0], own[1], own[2], normal[0], normal[1], normal[2] });
        }
    }

    private static double[] moved(double x, double y, double z, double w) {
        final double[] m = matrix, out = new double[3];
        for (int i = 0; i < 3; i++) out[i] = m[4 * i] * x + m[4 * i + 1] * y + m[4 * i + 2] * z + m[4 * i + 3] * w;
        return out;
    }

    public static int glGenLists(int range) {
        final int first = lists.size() + 1;
        for (int i = 0; i < range; i++) lists.put(first + i, new ArrayList<double[]>());
        return first;
    }

    public static void glNewList(int list, int mode) {
        recording = lists.get(list);
        recording.clear();
    }

    public static void glEndList() {
        recording = null;
    }

    public static void glCallList(int list) {
        draw(lists.get(list));
    }

    public static void glPushMatrix() {
        stack.add(matrix.clone());
    }

    public static void glPopMatrix() {
        matrix = stack.remove(stack.size() - 1);
    }

    public static void glTranslatef(float x, float y, float z) {
        final double[] to = moved(x, y, z, 1);
        for (int i = 0; i < 3; i++) matrix[4 * i + 3] = to[i];
    }

    /** Around one of the axes. */
    public static void glRotatef(float angle, float x, float y, float z) {
        final double sin = Math.sin(Math.toRadians(angle)), cos = Math.cos(Math.toRadians(angle));
        final int a = x != 0 ? 1 : y != 0 ? 2 : 0, b = (a + 1) % 3;
        for (int i = 0; i < 12; i += 4) {
            final double p = matrix[i + a], q = matrix[i + b];
            matrix[i + a] = p * cos + q * sin;
            matrix[i + b] = q * cos - p * sin;
        }
    }
}
