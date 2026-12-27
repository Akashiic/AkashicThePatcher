package com.gildedgames.the_aether.network.packets;

import com.gildedgames.the_aether.network.AetherClient;

public class PacketSendShouldCycle extends AetherPacket {
    private final boolean cycle;

    public PacketSendShouldCycle(boolean cycle) {
        this.cycle = cycle;
    }

    @Override
    public void handle(AetherClient client) {
        client.cycle = cycle ? 1 : 0;
    }
}
