package com.gtnewhorizons.angelica.api.tesr;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.opengl.GL11;

/** Notes down the mesh asked for and the color of this copy of it, or fails. */
public final class TesrMeshCache {
    public static final List<Object> keys = new ArrayList<>();
    public static final List<String> states = new ArrayList<>();
    public static boolean fail;

    public static void renderCached(Object key, TesrMeshBuilder builder) {
        if (fail) throw new IllegalStateException();
        keys.add(key);
        states.add(GL11.state());
    }
}
