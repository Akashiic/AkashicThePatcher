package matteroverdrive;

import cpw.mods.fml.common.gameevent.TickEvent;

public class MOWorld {
    public int ticks;

    public void onWorldTick(TickEvent.WorldTickEvent event) {
        ticks++;
    }
}
