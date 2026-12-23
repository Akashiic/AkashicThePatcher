package org.lwjgl.opengl;

/** The one of lwjgl3ify: there is no such object any more. */
public class GLContext {

    public static int asked;
    public static RuntimeException answer;

    public static Object getCapabilities() {
        asked++;
        throw answer;
    }
}
