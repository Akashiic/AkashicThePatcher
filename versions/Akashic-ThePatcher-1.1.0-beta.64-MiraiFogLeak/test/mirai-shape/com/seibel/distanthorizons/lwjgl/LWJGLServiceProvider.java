package com.seibel.distanthorizons.lwjgl;

/** Records GL_FOG instead of calling OpenGL. */
public final class LWJGLServiceProvider {
    public static boolean fog;
    public static final ILWJGLService LWJGL = new ILWJGLService() {
        @Override public void glEnable(int cap) { set(cap, true); }
        @Override public void glDisable(int cap) { set(cap, false); }
    };

    private static void set(int cap, boolean on) {
        if (cap != 2912) throw new AssertionError("unexpected capability " + cap);
        fog = on;
    }
}
