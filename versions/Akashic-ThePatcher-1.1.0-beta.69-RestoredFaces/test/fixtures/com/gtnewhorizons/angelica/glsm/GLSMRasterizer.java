package com.gtnewhorizons.angelica.glsm;

import com.gtnewhorizons.angelica.glsm.stacks.PolygonStateStack;

/** The state Angelica keeps, without the graphics card behind it. */
public final class GLSMRasterizer {

    private static final PolygonStateStack state = new PolygonStateStack(0);

    public static PolygonStateStack getPolygonState() {
        return state;
    }

    public static void glCullFace(int mode) {
        state.setCullFaceMode(mode);
    }

    public static void glFrontFace(int mode) {
        state.setFrontFace(mode);
    }
}
