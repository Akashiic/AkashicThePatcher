package com.akashic.thepatcher.module.steady;

/** The switches of this package (-Dakashic.steady.disable=true for all, or one per part, see README.md) and the frame. */
public final class SteadyFrames {

    public static final String DISABLE = "akashic.steady.disable";

    private static int frame;

    private SteadyFrames() {}

    public static boolean enabled(String part) {
        return !Boolean.getBoolean(DISABLE) && !Boolean.getBoolean("akashic." + part + ".disable");
    }

    /** Start of a frame, from Minecraft.runGameLoop. */
    public static void frame(boolean playing) {
        frame++;
        TickPacing.frame();
        ShaderVariants.frame(playing);
    }

    static int currentFrame() {
        return frame;
    }
}
