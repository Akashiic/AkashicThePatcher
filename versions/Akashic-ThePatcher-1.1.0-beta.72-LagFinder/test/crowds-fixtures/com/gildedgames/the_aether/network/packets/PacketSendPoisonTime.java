package com.gildedgames.the_aether.network.packets;

import net.minecraft.entity.player.EntityPlayer;

public class PacketSendPoisonTime extends PlayerPacket {
    public PacketSendPoisonTime(EntityPlayer player, int time) {
        super(player.func_145782_y(), 3, time);
    }
}
