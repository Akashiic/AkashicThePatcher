package org.lwjgl.openal;
public final class AL {
    static boolean created;
    public static void create() throws org.lwjgl.LWJGLException { created = true; }
    public static void destroy() { created = false; }
    public static boolean isCreated() { return created; }
}
