package com.gildedgames.the_aether.network.packets;

import com.gildedgames.the_aether.network.AetherClient;

public class PacketSendEternalDay extends AetherPacket {
    private final boolean day;

    public PacketSendEternalDay(boolean day) {
        this.day = day;
    }

    @Override
    public void handle(AetherClient client) {
        client.day = day ? 1 : 0;
    }
}
