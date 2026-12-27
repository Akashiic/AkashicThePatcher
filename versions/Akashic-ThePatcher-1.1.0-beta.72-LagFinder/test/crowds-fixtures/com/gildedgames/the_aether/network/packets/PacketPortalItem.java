package com.gildedgames.the_aether.network.packets;

import com.gildedgames.the_aether.network.AetherClient;

import net.minecraft.entity.player.EntityPlayer;

/** Nothing on the other side reads it. */
public class PacketPortalItem extends AetherPacket {
    public PacketPortalItem(EntityPlayer player, boolean gift) {}

    @Override
    public void handle(AetherClient client) {}
}
