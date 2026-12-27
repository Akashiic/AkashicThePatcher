package com.gildedgames.the_aether.network.packets;

public class PacketCapeChanged extends PlayerPacket {
    public PacketCapeChanged(int entity, boolean info) {
        super(entity, 2, info ? 1 : 0);
    }
}
