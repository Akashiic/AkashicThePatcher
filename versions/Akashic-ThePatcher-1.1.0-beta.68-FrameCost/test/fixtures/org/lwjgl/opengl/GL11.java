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
