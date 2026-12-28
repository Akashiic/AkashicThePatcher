package com.akashic.thepatcher.module.framecost;

import com.gtnewhorizons.angelica.glsm.GLSMRasterizer;
import com.gtnewhorizons.angelica.glsm.states.PolygonState;

/** Which side of each face Angelica hides, as one number. Without Angelica this class cannot be loaded (see DrawStates). */
final class FaceStates {

    private FaceStates() {}

    static int get() {
        final PolygonState state = GLSMRasterizer.getPolygonState();
        return state.getCullFaceMode() << 16 | state.getFrontFace();
    }

    static void set(int state) {
        GLSMRasterizer.glCullFace(state >>> 16);
        GLSMRasterizer.glFrontFace(state & 0xFFFF);
    }
}
