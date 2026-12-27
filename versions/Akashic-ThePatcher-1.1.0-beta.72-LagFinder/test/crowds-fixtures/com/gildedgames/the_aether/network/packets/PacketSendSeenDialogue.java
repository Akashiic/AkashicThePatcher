package com.gildedgames.the_aether.network.packets;

import net.minecraft.entity.player.EntityPlayer;

public class PacketSendSeenDialogue extends PlayerPacket {
    public PacketSendSeenDialogue(EntityPlayer player, boolean seen) {
        super(player.func_145782_y(), 4, seen ? 1 : 0);
    }
}
