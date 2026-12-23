package com.akashic.thepatcher.module.dimensionswitch;

import net.minecraft.client.multiplayer.WorldClient;

/** What the fixes of this package share: which thread is the game's, the current frame and when the world last changed. */
public final class DimensionSwitch {

    /** Off switch for everything here; each part also has its own. */
    public static final String DISABLE = "akashic.dimensionSwitch.disable";

    private static final long LOADING_SCREEN_WAIT = enabled("loadingScreenCache") ? Long.MAX_VALUE : 1000000000L;

    private static volatile Thread clientThread;
    private static volatile long changedAt;
    private static volatile boolean changed;
    private static int frame;

    private DimensionSwitch() {}

    static boolean enabled(String part) {
        return !Boolean.getBoolean(DISABLE) && !Boolean.getBoolean("akashic." + part + ".disable");
    }

    /** Start of a frame, from Minecraft.runGameLoop. */
    public static void frame(WorldClient current) {
        if (clientThread == null) {
            clientThread = Thread.currentThread();
        }
        frame++;
        OldWorlds.frame(current);
    }

    /** From Minecraft.loadWorld: either can be null. */
    public static void worldChanged(WorldClient old, WorldClient world) {
        if (old != null && old != world) {
            OldWorlds.left(old);
        }
        if (world == null) {
            return;
        }
        changedAt = System.nanoTime();
        changed = true;
    }

    /** How long the cinematic menu keeps the pictures of the loading screen after it closes, in ns (it was 1 s). */
    public static long loadingScreenWait() {
        return LOADING_SCREEN_WAIT;
    }

    static int currentFrame() {
        return frame;
    }

    static boolean onClientThread() {
        return Thread.currentThread() == clientThread;
    }

    static boolean changedWithin(long nanos) {
        return changed && System.nanoTime() - changedAt < nanos;
    }
}
