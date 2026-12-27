package com.gildedgames.the_aether.network.packets;

import com.gildedgames.the_aether.network.AetherClient;

import cpw.mods.fml.common.network.simpleimpl.IMessage;

public abstract class AetherPacket implements IMessage {
    public abstract void handle(AetherClient client);
}
