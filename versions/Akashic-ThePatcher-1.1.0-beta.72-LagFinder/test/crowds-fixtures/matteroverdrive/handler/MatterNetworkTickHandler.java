package matteroverdrive.handler;

import cpw.mods.fml.common.gameevent.TickEvent;

import matteroverdrive.api.network.IMatterNetworkHandler;
import matteroverdrive.tile.IMOTickable;

import net.minecraft.world.World;

public class MatterNetworkTickHandler {
    public int before, after;

    public void onWorldTickPre(TickEvent.Phase phase, World world) {
        before++;
    }

    public void onWorldTickPost(TickEvent.Phase phase, World world) {
        after++;
    }

    public void updateHandler(IMatterNetworkHandler handler, TickEvent.Phase phase, World world) {
        ((IMOTickable) handler).onServerTick(phase, world);
    }
}
