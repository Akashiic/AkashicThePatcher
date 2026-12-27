package com.akashic.thepatcher.module.crowds;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.List;

import cpw.mods.fml.common.gameevent.TickEvent;

import matteroverdrive.tile.IMOTickable;

import net.minecraft.world.World;

/**
 * Matter Overdrive goes through every tile entity of every world at the start and at the end of each tick, to find its own.
 *
 * Its loop is the same, but only stops at the places in the list where one of its own is. They are found once at the start of the
 * tick and used again at its end, as long as nothing was added to the list or taken from it: that is what the iterator is kept for,
 * which refuses to go on after a change. When a machine changes the list in the middle of the loop, the rest of the loop goes place
 * by place, as it always did.
 *
 * Worlds tick one after the other on the thread of the server, so one memory is enough for all.
 */
public final class Tickables {

    private static World world;
    private static List<?> list;
    /** Made when the places were found. Each question if the list changed takes one of its steps. */
    private static Iterator<?> unchanged;
    private static int steps;
    private static int[] places = new int[16];
    private static int count, at;
    /** How many tiles were looked at, for the tests. */
    static long looked;

    private Tickables() {}

    /** The first place to stop at, not before this one. */
    public static int first(int from, TickEvent.WorldTickEvent event) {
        final List<?> tiles = event.world.field_147482_g;
        // Another kind of list may allow changes without a word.
        if (tiles.getClass() != ArrayList.class) {
            forget();
            return from;
        }
        if (event.phase != TickEvent.Phase.END || world != event.world || list != tiles || changed()) find(event.world, tiles);
        at = 0;
        return place(event);
    }

    /** The next place to stop at, after this one. */
    public static int next(int last, TickEvent.WorldTickEvent event) {
        if (unchanged == null || world != event.world) return last + 1;
        if (list != event.world.field_147482_g || changed()) {
            forget();
            return last + 1;
        }
        at++;
        return place(event);
    }

    private static int place(TickEvent.WorldTickEvent event) {
        if (at < count) return places[at];
        // The end of the loop. Nothing of the world is kept from one tick to the next.
        if (event.phase == TickEvent.Phase.END) forget();
        return Integer.MAX_VALUE;
    }

    private static void find(World in, List<?> tiles) {
        final int size = tiles.size();
        count = 0;
        for (int i = 0; i < size; i++) {
            if (!(tiles.get(i) instanceof IMOTickable)) continue;
            if (count == places.length) places = Arrays.copyOf(places, count * 2);
            places[count++] = i;
        }
        looked += size;
        world = in;
        list = tiles;
        unchanged = tiles.iterator();
        steps = size;
    }

    private static boolean changed() {
        // An empty list has no step to take: looking through it again costs nothing.
        if (unchanged == null || steps == 0) return true;
        try {
            unchanged.next();
        } catch (ConcurrentModificationException error) {
            return true;
        }
        if (--steps == 0) {
            unchanged = list.iterator();
            steps = list.size();
        }
        return false;
    }

    private static void forget() {
        world = null;
        list = null;
        unchanged = null;
    }
}
