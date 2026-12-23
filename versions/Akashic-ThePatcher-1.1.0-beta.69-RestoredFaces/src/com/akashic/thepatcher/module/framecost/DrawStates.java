package com.akashic.thepatcher.module.framecost;

import java.util.HashSet;
import java.util.Set;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizons.angelica.glsm.GLSMRasterizer;
import com.gtnewhorizons.angelica.glsm.states.PolygonState;

/**
 * Which side of each face is hidden. The game chooses it once, at the start, so a renderer that leaves it changed turns
 * everything inside out until another one happens to put it back: solid blocks vanish, the hand is seen from the inside,
 * and the texts and the map of the HUD are gone. It is now put back after each renderer and at the start of each frame.
 */
public final class DrawStates {

    public static final String DISABLE = "akashic.drawStates.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final int BACK = 1029, COUNTER_CLOCKWISE = 2305;
    private static final Set<String> named = new HashSet<>();
    /** Times the state had to be put back; the debugger tells it. */
    public static volatile int repairs;

    private DrawStates() {}

    static int save() {
        final PolygonState state = GLSMRasterizer.getPolygonState();
        return state.getCullFaceMode() << 16 | state.getFrontFace();
    }

    static void restore(int saved, Class<?> renderer) {
        if (enabled && save() != saved) apply(saved, renderer.getName());
    }

    /** Start of a frame, before anything is drawn. */
    public static void frame() {
        if (!enabled) return;
        try {
            final int first = BACK << 16 | COUNTER_CLOCKWISE;
            if (save() != first) apply(first, "the last frame");
        } catch (LinkageError e) {
            enabled = false;
            BundleLog.info("Side of the faces not watched: no Angelica (" + e + ").");
        }
    }

    private static void apply(int state, String after) {
        repairs++;
        if (named.add(after)) BundleLog.info("Faces were left inside out by " + after + "; put back.");
        GLSMRasterizer.glCullFace(state >>> 16);
        GLSMRasterizer.glFrontFace(state & 0xFFFF);
    }
}
