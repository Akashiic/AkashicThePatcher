package com.akashic.thepatcher.module.trims;

import java.lang.ref.WeakReference;

import electroblob.wizardry.WizardryUtilities;
import electroblob.wizardry.item.ItemWand;
import mekanism.api.MekanismAPI;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

/** What the player aims at, looked up by several mods in each frame, or for each creature drawn, although few of the answers are used. */
public final class Aims {

    private Aims() {}

    /**
     * Electroblob's Wizardry asks for each living creature that is drawn, and uses the answer only for a player who sneaks
     * with a wand in the hand.
     */
    public static MovingObjectPosition wand(World world, EntityLivingBase player, double range) {
        if (player == null || !player.func_70093_af()) return null;
        final ItemStack held = player.func_70694_bm();
        return held != null && held.func_77973_b() instanceof ItemWand ? WizardryUtilities.standardEntityRayTrace(world, player, range) : null;
    }

    /** Mekanism uses it only for the text of its debug mode. */
    public static MovingObjectPosition debug(EntityPlayer player, double range, float partial) {
        return MekanismAPI.debug ? player.func_70614_a(range, partial) : null;
    }

    /** The last answer of one overlay. It is good for the rest of the tick: creatures only move from one tick to the next. */
    private static final class Seen {
        WeakReference<Entity> by = new WeakReference<Entity>(null);
        WeakReference<Entity> entity;
        int tick;
    }

    private static final Seen[] SEEN = { new Seen(), new Seen() };

    private static Entity player() {
        final Minecraft game = Minecraft.func_71410_x();
        return game == null ? null : game.field_71439_g;
    }

    /** Whether the overlay (0 OreSpawn, 1 Infernal Mobs) already looked in this tick. Only the client thread draws overlays. */
    public static boolean known(int overlay) {
        final Entity player = player();
        final Seen seen = SEEN[overlay];
        return player != null && seen.by.get() == player && seen.tick == player.field_70173_aa;
    }

    public static Entity last(int overlay) {
        final WeakReference<Entity> entity = SEEN[overlay].entity;
        final Entity there = entity == null ? null : entity.get();
        return there == null || there.field_70128_L ? null : there;
    }

    /** Keeps the answer that the overlay just found, and gives it back. */
    public static Entity keep(Entity found, int overlay) {
        final Entity player = player();
        if (player != null) {
            final Seen seen = SEEN[overlay];
            if (seen.by.get() != player) seen.by = new WeakReference<Entity>(player);
            seen.entity = found == null ? null : new WeakReference<Entity>(found);
            seen.tick = player.field_70173_aa;
        }
        return found;
    }
}
