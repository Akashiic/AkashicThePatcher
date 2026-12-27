package com.gildedgames.the_aether;

import com.gildedgames.the_aether.items.ItemsAether;
import com.gildedgames.the_aether.network.AetherNetwork;
import com.gildedgames.the_aether.network.packets.PacketSendEternalDay;
import com.gildedgames.the_aether.network.packets.PacketSendShouldCycle;
import com.gildedgames.the_aether.world.AetherData;
import com.gildedgames.the_aether.world.AetherWorldProvider;

import cpw.mods.fml.common.ObfuscationReflectionHelper;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.world.WorldProvider;

public class AetherEventHandler {
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (!event.world.field_72995_K) {
            AetherData data = AetherData.getInstance(event.world);
            WorldProvider provider = event.world.field_73011_w;
            if (provider instanceof AetherWorldProvider) {
                AetherWorldProvider providerAether = (AetherWorldProvider) provider;
                providerAether.setIsEternalDay(data.isEternalDay());
                AetherNetwork.sendToAll(new PacketSendEternalDay(providerAether.getIsEternalDay()));
                providerAether.setShouldCycleCatchup(data.isShouldCycleCatchup());
                AetherNetwork.sendToAll(new PacketSendShouldCycle(providerAether.getShouldCycleCatchup()));
            }
        }
        for (Object entity : event.world.field_72996_f) {
            if (entity instanceof EntityItem) {
                EntityItem entityItem = (EntityItem) entity;
                if (entityItem.func_92059_d().func_77973_b() == ItemsAether.dungeon_key) {
                    ObfuscationReflectionHelper.setPrivateValue(Entity.class, entityItem, true, "invulnerable", "field_83001_bt");
                }
            }
        }
    }
}
