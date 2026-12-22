package org.lwjgl.opengl;

/** Gate shape: the calls of the line renderer, without a GL context. Never shipped. */
public final class GL11 {
    public static final int GL_GREATER = 0x204, GL_LIGHTING = 0xB50, GL_DEPTH_TEST = 0xB71, GL_BLEND = 0xBE2, GL_TEXTURE_2D = 0xDE1;
    public static void glAlphaFunc(int a, float b) {}
    public static void glNormal3f(float a, float b, float c) {}
    public static void glDisable(int a) {}
    public static void glEnable(int a) {}
    public static void glDepthMask(boolean a) {}
    public static void glColor4f(float a, float b, float c, float d) {}
    public static void glPushMatrix() {}
    public static void glPopMatrix() {}
    public static void glTranslatef(float a, float b, float c) {}
    public static void glRotatef(float a, float b, float c, float d) {}
    public static void glScalef(float a, float b, float c) {}
}
