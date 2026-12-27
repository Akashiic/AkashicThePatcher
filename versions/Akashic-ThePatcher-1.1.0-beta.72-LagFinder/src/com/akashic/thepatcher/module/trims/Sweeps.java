package com.akashic.thepatcher.module.trims;

import java.lang.ref.WeakReference;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

/** Rounds over long lists that do not have to be made in each frame or tick. */
public final class Sweeps {

    private static final int EVERY = 20;

    private Sweeps() {}

    private static int turn;

    /**
     * Minecraft Transit Railway goes through all its resources in each tick, only to let go of the ones that were not used
     * lately. Whether one is too old to be used is asked again at the use, so the round can come once a second.
     */
    public static void release(Iterable<?> resources, Consumer<Object> action) {
        if (++turn < EVERY) return;
        turn = 0;
        for (Object resource : resources) action.accept(resource);
    }

    private static WeakReference<World> fogWorld = new WeakReference<World>(null);
    private static long fogTime;

    /**
     * Dynamic Surroundings looks at the biome of each column around the player for the colour of the fog, and looks again in the
     * next frame while a column is not loaded. It asked the opposite, so it looked in each frame. With the question put
     * right it would not see a biome that changed under a player who stands still: once a second it looks anyway.
     */
    public static boolean fogDue(boolean due) {
        final World world = Minecraft.func_71410_x().field_71441_e;
        if (world == null) return true;
        final long time = world.func_82737_E();
        if (!due && fogWorld.get() == world && time - fogTime >= 0 && time - fogTime < EVERY) return false;
        if (fogWorld.get() != world) fogWorld = new WeakReference<World>(world);
        fogTime = time;
        return true;
    }

    public static boolean fogMissing(World world, int x, int y, int z) {
        return !world.func_72899_e(x, y, z);
    }
}
