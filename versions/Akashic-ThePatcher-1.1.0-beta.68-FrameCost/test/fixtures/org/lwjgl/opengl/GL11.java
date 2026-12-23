package org.lwjgl.opengl;

import java.util.ArrayList;
import java.util.List;

/** Notes down what would be drawn: each vertex with the color it ends up with. */
public final class GL11 {
    /** One vertex: x, y, z, u, v, then red, green, blue. */
    public static final List<double[]> drawn = new ArrayList<>();
    public static int draws;
    public static double[] color = { 1, 1, 1 };

    public static void glBindTexture(int target, int texture) {}

    /** The state that a cached mesh is drawn with. */
    public static float[] tint = { 1, 1, 1, 1 };
    public static String light = "";
    public static String at = "";
    public static int depth;
    private static boolean cull;
    private static int face;

    public static String state() {
        return java.util.Arrays.toString(tint) + " light " + light + " at " + at + " cull " + cull + " " + face;
    }

    public static boolean glIsEnabled(int state) {
        return state == 2884 && cull;
    }

    public static void glEnable(int state) {
        if (state == 2884) cull = true;
    }

    public static void glDisable(int state) {
        if (state == 2884) cull = false;
    }

    public static void glCullFace(int side) {
        face = side;
    }

    public static float width = 1;

    public static float glGetFloat(int state) {
        return width;
    }

    public static void glLineWidth(float value) {
        width = value;
    }

    public static void glBlendFunc(int source, int target) {}

    public static void glPushMatrix() {
        depth++;
    }

    public static void glPopMatrix() {
        depth--;
        at = "";
    }

    public static void glTranslated(double x, double y, double z) {
        at = x + "," + y + "," + z;
    }

    public static void glColor4f(float red, float green, float blue, float alpha) {
        tint = new float[] { red, green, blue, alpha };
    }

    public static void glColor3d(double red, double green, double blue) {
        color = new double[] { red, green, blue };
    }

    /** Vertices without a color of their own take the current one. */
    public static void draw(List<double[]> vertices) {
        draws++;
        for (double[] at : vertices) {
            final double[] own = at.length > 5 ? new double[] { at[5], at[6], at[7] } : color;
            drawn.add(new double[] { at[0], at[1], at[2], at[3], at[4], own[0], own[1], own[2] });
        }
    }
}
