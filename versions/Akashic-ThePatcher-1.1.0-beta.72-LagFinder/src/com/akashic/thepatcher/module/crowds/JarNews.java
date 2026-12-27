package com.akashic.thepatcher.module.crowds;

import flaxbeard.thaumicexploration.tile.TileEntityBoundJar;

import net.minecraft.world.World;

import thaumcraft.api.aspects.Aspect;

/**
 * A bound jar of Thaumic Exploration sent its content to every player near it on each tick, whatever happened, and the part of the
 * world around it was drawn again each time.
 *
 * Now the last of its four calls only goes on when something that is sent is not as it was the last time, and every five seconds. The
 * other three, for a change of the content and for the glow after it, are as they were.
 */
public final class JarNews {

    static final int EVERY = 100;

    private int glow, amount, color;
    private Aspect aspect;
    private String network;
    private long told;

    private JarNews() {}

    /** In place of world.markBlockForUpdate(x, y, z). Gives back what was told, for the next time. */
    public static JarNews tell(World world, int x, int y, int z, TileEntityBoundJar jar, JarNews last) {
        final long now = world.func_82737_E();
        final JarNews news = last == null ? new JarNews() : last;
        final int color = jar.getSealColor();
        final boolean beat = last == null || now - news.told >= EVERY || now < news.told;
        if (!beat && news.glow == jar.accessTicks && news.amount == jar.amount && news.aspect == jar.aspect && news.color == color
            && (news.network == null ? jar.networkName == null : news.network.equals(jar.networkName))) return news;
        news.glow = jar.accessTicks;
        news.amount = jar.amount;
        news.aspect = jar.aspect;
        news.color = color;
        news.network = jar.networkName;
        // Jars that are loaded together do not all have their turn in the same tick.
        if (beat) news.told = last == null ? now - Math.floorMod(x * 31 + y * 17 + z * 7, EVERY) : now;
        world.func_147471_g(x, y, z);
        return news;
    }
}
