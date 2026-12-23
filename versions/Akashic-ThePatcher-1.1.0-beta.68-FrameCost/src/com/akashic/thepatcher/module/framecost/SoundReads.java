package com.akashic.thepatcher.module.framecost;

import net.minecraft.util.ResourceLocation;

/**
 * Dynamic Surroundings keeps the small sounds in memory, and reads the file of each one the first time it plays, on the
 * game's thread: with a slow disk the frame waits for it (409 ms in one session). A sound without bytes in memory is
 * read by the sound thread when it opens it, which is what the mod already does with the big ones; the sound library
 * then keeps the decoded sound.
 */
public final class SoundReads {

    public static final String DISABLE = "akashic.soundReads.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private SoundReads() {}

    /** First thing in SoundCache.getBuffer. @return whether the sound must be read when it is opened */
    public static boolean later(ResourceLocation sound) {
        // The mod plays its own silence in the place of a sound it cannot read, so that one stays in memory.
        return enabled && !sound.func_110623_a().endsWith("/silence.ogg");
    }
}
