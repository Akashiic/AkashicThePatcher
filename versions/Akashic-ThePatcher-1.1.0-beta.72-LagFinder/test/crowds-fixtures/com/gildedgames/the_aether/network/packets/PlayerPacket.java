package com.gildedgames.the_aether.network.packets;

import com.gildedgames.the_aether.network.AetherClient;

public abstract class PlayerPacket extends AetherPacket {
    private final int id, slot, value;

    PlayerPacket(int id, int slot, int value) {
        this.id = id;
        this.slot = slot;
        this.value = value;
    }

    @Override
    public void handle(AetherClient client) {
        final int[] state = client.players.get(id);
        if (state != null) state[slot] = value;
    }
}
