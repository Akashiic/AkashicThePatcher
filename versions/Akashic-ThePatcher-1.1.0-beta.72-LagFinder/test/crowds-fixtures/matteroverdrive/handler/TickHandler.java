package matteroverdrive.handler;

import cpw.mods.fml.common.gameevent.TickEvent;

import matteroverdrive.MatterOverdrive;
import matteroverdrive.api.network.IMatterNetworkHandler;
import matteroverdrive.tile.IMOTickable;
import matteroverdrive.util.Level;

import net.minecraft.tileentity.TileEntity;

public class TickHandler {
    public final MatterNetworkTickHandler matterNetworkTickHandler = new MatterNetworkTickHandler();

    @SuppressWarnings("static-access")
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.side.isServer()) {
            this.matterNetworkTickHandler.onWorldTickPre(event.phase, event.world);
            int tileEntityListSize = event.world.field_147482_g.size();
            for (int i = 0; i < tileEntityListSize; ++i) {
                try {
                    TileEntity tileEntity = (TileEntity) event.world.field_147482_g.get(i);
                    if (tileEntity instanceof IMOTickable) {
                        if (tileEntity instanceof IMatterNetworkHandler) {
                            this.matterNetworkTickHandler.updateHandler((IMatterNetworkHandler) tileEntity, event.phase, event.world);
                        } else {
                            ((IMOTickable) tileEntity).onServerTick(event.phase, event.world);
                        }
                    }
                } catch (Throwable e) {
                    MatterOverdrive.log.log(Level.ERROR, e, "There was an Error while updating Matter Overdrive Tile Entities.");
                    return;
                }
            }
            this.matterNetworkTickHandler.onWorldTickPost(event.phase, event.world);
        }
        MatterOverdrive.moWorld.onWorldTick(event);
    }
}
