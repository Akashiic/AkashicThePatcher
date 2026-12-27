package com.gildedgames.the_aether.network;

import com.gildedgames.the_aether.network.packets.AetherPacket;

import cpw.mods.fml.common.network.simpleimpl.IMessage;

public class AetherNetwork {
    public static int sent;
    public static final StringBuilder ORDER = new StringBuilder();

    public static void sendToAll(IMessage message) {
        sent++;
        if (ORDER.length() < 2000) ORDER.append(message.getClass().getSimpleName()).append(' ');
        for (AetherClient client : AetherClient.ALL) ((AetherPacket) message).handle(client);
    }
}
