package com.akashic.thepatcher.module.crowds;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * Night vision of the helmets of IndustrialUpgrade and IndustrialCraft 2.
 *
 * They gave the player the effect again on each tick, for 15 seconds each time, and each time the server sent it. Now it is given
 * again when it is missing, when less than 11 seconds are left of it, or 4 seconds after the last time. The game makes the light
 * flicker in the last 10 seconds. The time is measured too, because on a slow server the effect runs out faster for the player's own
 * game than for the server. The helmets use the same energy.
 */
public final class NightVision {

    static final int ENOUGH = 220;
    static final long AGAIN = 4_000_000_000L;

    /** Only used by the thread of the server. */
    private static final Map<EntityPlayer, Long> GIVEN = new WeakHashMap<>();

    private NightVision() {}

    /** In place of player.addPotionEffect(effect). */
    public static void renew(EntityPlayer player, PotionEffect effect) {
        if (due(player, System.nanoTime())) player.func_70690_d(effect);
    }

    static boolean due(EntityPlayer player, long now) {
        final PotionEffect active = player.func_70660_b(Potion.field_76439_r);
        final boolean low = active == null || active.func_76459_b() < ENOUGH;
        // In the player's own game nothing is sent, and there is no other clock.
        if (player.field_70170_p.field_72995_K) return low;
        final Long last = GIVEN.get(player);
        if (!low && last != null && now - last < AGAIN) return false;
        GIVEN.put(player, now);
        return true;
    }
}
