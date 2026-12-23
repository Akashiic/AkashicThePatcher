package org.lwjgl.opengl;

import java.nio.IntBuffer;

/** Keeps the picture that the game sends, instead of a graphics card. */
public final class GL11 {
    public static int[] received;
    public static int width, stripes;

    public static final int GL_LINES = 1, GL_TRIANGLES = 4, GL_LINE_WIDTH = 2849;
    public static float line = 1.5F;

    public static float glGetFloat(int name) {
        return line;
    }

    public static void glLineWidth(float width) {
        line = width;
    }

    public static int glGenTextures() {
        return 1;
    }

    public static void glDeleteTextures(int texture) {}

    public static void glBindTexture(int target, int texture) {}

    public static void glTexImage2D(int target, int level, int kind, int columns, int rows, int border, int format, int type, IntBuffer pixels) {}

    public static void glTexParameteri(int target, int name, int value) {}

    public static void glTexParameterf(int target, int name, float value) {}

    public static void glTexSubImage2D(int target, int level, int x, int y, int columns, int rows, int format, int type, IntBuffer pixels) {
        if (received == null) return;
        stripes++;
        if (x != 5 || columns != width || pixels.remaining() != columns * rows) throw new IllegalArgumentException("shape of the stripe");
        pixels.duplicate().get(received, (y - 9) * width, columns * rows);
    }
}
