package org.lwjgl.openal;

/** No sound card in the gate. */
public final class AL {
    private static boolean created;

    public static void create() {
        created = true;
    }

    public static void destroy() {
        created = false;
    }

    public static boolean isCreated() {
        return created;
    }
}
