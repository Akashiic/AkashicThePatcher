package com.gildedgames.the_aether.player;

import com.gildedgames.the_aether.network.AetherNetwork;
import com.gildedgames.the_aether.network.packets.PacketCapeChanged;
import com.gildedgames.the_aether.network.packets.PacketPerkChanged;
import com.gildedgames.the_aether.network.packets.PacketPortalItem;
import com.gildedgames.the_aether.network.packets.PacketSendPoisonTime;
import com.gildedgames.the_aether.network.packets.PacketSendSeenDialogue;
import com.gildedgames.the_aether.player.perks.util.EnumAetherPerkType;

import net.minecraft.entity.player.EntityPlayer;

public class PlayerAether {
    private final EntityPlayer player;
    public boolean shouldRenderHalo, shouldRenderGlow, shouldRenderCape, seenSpiritDialog, shouldGetPortal, isPoisoned;
    public int poisonTime;

    public PlayerAether(EntityPlayer player) {
        this.player = player;
    }

    public EntityPlayer getEntity() {
        return player;
    }

    public void onUpdate() {
        if (!this.player.field_70170_p.field_72995_K) {
            AetherNetwork.sendToAll(new PacketPerkChanged(this.getEntity().func_145782_y(), EnumAetherPerkType.Halo, this.shouldRenderHalo));
            AetherNetwork.sendToAll(new PacketPerkChanged(this.getEntity().func_145782_y(), EnumAetherPerkType.Glow, this.shouldRenderGlow));
            AetherNetwork.sendToAll(new PacketCapeChanged(this.getEntity().func_145782_y(), this.shouldRenderCape));
            AetherNetwork.sendToAll(new PacketSendPoisonTime(this.getEntity(), this.poisonTime));
            AetherNetwork.sendToAll(new PacketSendSeenDialogue(this.getEntity(), this.seenSpiritDialog));
            AetherNetwork.sendToAll(new PacketPortalItem(this.getEntity(), this.shouldGetPortal));
        }
        if (this.isPoisoned) {
            if (this.poisonTime > 0) {
                --this.poisonTime;
            } else {
                this.poisonTime = 0;
                this.isPoisoned = false;
            }
        }
    }
}
