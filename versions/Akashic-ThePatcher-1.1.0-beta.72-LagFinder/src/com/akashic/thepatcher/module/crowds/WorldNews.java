package com.akashic.thepatcher.module.crowds;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.gildedgames.the_aether.items.ItemsAether;
import com.gildedgames.the_aether.network.AetherNetwork;
import com.gildedgames.the_aether.world.AetherWorldProvider;

import cpw.mods.fml.common.ObfuscationReflectionHelper;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

/**
 * What The Aether does with each world, which it did at the start and at the end of each tick.
 *
 * It told every player two flags about the sky of the Aether, 80 messages a second. Now they go out at the end of the tick, when one
 * changed, when a player comes to the Aether, and once a second.
 *
 * It looked at every entity of every world for dropped dungeon keys, to make them indestructible. Now a key is made so when it
 * enters the world, before it can be hurt, and the search, for a key that something else put into an item that was already there, runs
 * every ten ticks, or in the same tick after an item entered without content.
 */
public final class WorldNews {

    static final int EVERY = 20, SEARCH = 10;
    /** The slot of the item in the watched data of an EntityItem. */
    private static final int CONTENT = 10;

    private static final class State {
        /** 0 or 1, -1 when a player must be told again. */
        int day = -1, cycle = -1, dayTicks, cycleTicks, searchTicks;
        boolean search;
    }

    private static final Map<World, State> STATES = Collections.synchronizedMap(new WeakHashMap<World, State>());

    private WorldNews() {}

    private static State of(World world) {
        State state = STATES.get(world);
        if (state == null) STATES.put(world, state = new State());
        return state;
    }

    /** The two flags are set just before, at the start of the tick too. */
    public static void day(IMessage message, TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        final State state = of(event.world);
        final int now = ((AetherWorldProvider) event.world.field_73011_w).getIsEternalDay() ? 1 : 0;
        if (now == state.day && ++state.dayTicks < EVERY) return;
        state.day = now;
        state.dayTicks = 0;
        AetherNetwork.sendToAll(message);
    }

    public static void cycle(IMessage message, TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        final State state = of(event.world);
        final int now = ((AetherWorldProvider) event.world.field_73011_w).getShouldCycleCatchup() ? 1 : 0;
        if (now == state.cycle && ++state.cycleTicks < EVERY) return;
        state.cycle = now;
        state.cycleTicks = 0;
        AetherNetwork.sendToAll(message);
    }

    /** The entities to search for keys. */
    public static Iterator<?> entities(List<?> loaded, TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return Collections.emptyIterator();
        final State state = of(event.world);
        if (++state.searchTicks < SEARCH && !state.search) return Collections.emptyIterator();
        state.searchTicks = 0;
        state.search = false;
        return loaded.iterator();
    }

    /** Something enters a world. The other side did nothing about it before either. */
    public static void joined(EntityJoinWorldEvent event) {
        if (event.world.field_72995_K) return;
        final Entity entity = event.entity;
        if (entity instanceof EntityItem) {
            // Not with func_92059_d, which writes an error when there is no item yet.
            final ItemStack stack = entity.func_70096_w().func_82710_f(CONTENT);
            if (stack == null) {
                of(event.world).search = true;
            } else if (stack.func_77973_b() == ItemsAether.dungeon_key) {
                ObfuscationReflectionHelper.setPrivateValue(Entity.class, entity, true, "invulnerable", "field_83001_bt");
            }
        } else if (entity instanceof EntityPlayer && event.world.field_73011_w instanceof AetherWorldProvider) {
            final State state = of(event.world);
            state.day = state.cycle = -1;
        }
    }
}
