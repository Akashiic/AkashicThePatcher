package com.gildedgames.the_aether.network.packets;

import com.gildedgames.the_aether.player.perks.util.EnumAetherPerkType;

public class PacketPerkChanged extends PlayerPacket {
    public PacketPerkChanged(int entity, EnumAetherPerkType type, boolean info) {
        super(entity, type == EnumAetherPerkType.Halo ? 0 : 1, info ? 1 : 0);
    }
}
