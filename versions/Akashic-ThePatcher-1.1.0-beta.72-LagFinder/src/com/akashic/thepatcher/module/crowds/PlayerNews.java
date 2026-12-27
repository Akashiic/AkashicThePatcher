package com.akashic.thepatcher.module.crowds;

import com.gildedgames.the_aether.network.AetherNetwork;
import com.gildedgames.the_aether.network.packets.PacketCapeChanged;
import com.gildedgames.the_aether.network.packets.PacketPerkChanged;
import com.gildedgames.the_aether.network.packets.PacketPortalItem;
import com.gildedgames.the_aether.network.packets.PacketSendPoisonTime;
import com.gildedgames.the_aether.network.packets.PacketSendSeenDialogue;
import com.gildedgames.the_aether.player.PlayerAether;
import com.gildedgames.the_aether.player.perks.util.EnumAetherPerkType;

import net.minecraft.entity.player.EntityPlayer;

/**
 * What The Aether tells everybody about one player: halo, glow, cape, poison, a dialogue and a gift. It sent these six messages for
 * each player to each player on every tick, 120 a second for each pair of players, nearly always with the same content.
 *
 * Now a message goes out when its value changed, and all of them once a second, so that who comes near later has them after a second at
 * most. A player who joins, comes back to life or goes to another dimension is told in full at once. The time of the poison goes out on
 * every tick while it runs, as before, because the clients count on their own in between.
 *
 * It lives in a field of the player's own data, and goes with it.
 */
public final class PlayerNews {

    /** In ticks of the world. */
    static final int EVERY = 20;

    private int id, dimension;
    private boolean halo, glow, cape, dialogue, portal;
    private int poison;
    private long told;

    private PlayerNews() {}

    /** In place of the six messages. Gives back what was told, for the next time. */
    public static PlayerNews tell(boolean client, PlayerAether data, PlayerNews last) {
        if (client) return last;
        final EntityPlayer player = data.getEntity();
        final int id = player.func_145782_y(), dimension = player.field_71093_bK;
        final long now = player.field_70170_p.func_82737_E();
        final PlayerNews news = last == null ? new PlayerNews() : last;
        final boolean first = last == null || news.id != id || news.dimension != dimension;
        final boolean all = first || now - news.told >= EVERY || now < news.told;

        if (all || news.halo != data.shouldRenderHalo) {
            AetherNetwork.sendToAll(new PacketPerkChanged(id, EnumAetherPerkType.Halo, news.halo = data.shouldRenderHalo));
        }
        if (all || news.glow != data.shouldRenderGlow) {
            AetherNetwork.sendToAll(new PacketPerkChanged(id, EnumAetherPerkType.Glow, news.glow = data.shouldRenderGlow));
        }
        if (all || news.cape != data.shouldRenderCape) {
            AetherNetwork.sendToAll(new PacketCapeChanged(id, news.cape = data.shouldRenderCape));
        }
        if (all || data.poisonTime != 0 || news.poison != 0) {
            AetherNetwork.sendToAll(new PacketSendPoisonTime(player, news.poison = data.poisonTime));
        }
        if (all || news.dialogue != data.seenSpiritDialog) {
            AetherNetwork.sendToAll(new PacketSendSeenDialogue(player, news.dialogue = data.seenSpiritDialog));
        }
        if (all || news.portal != data.shouldGetPortal) {
            AetherNetwork.sendToAll(new PacketPortalItem(player, news.portal = data.shouldGetPortal));
        }

        if (all) {
            // After the first time, each player has a turn of its own in the second.
            news.told = first ? now - Math.floorMod(id * 7, EVERY) : now;
            news.id = id;
            news.dimension = dimension;
        }
        return news;
    }
}
