package Reika.DragonAPI.Instantiable.Event;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.ListenerList;
import net.minecraft.world.World;

public class BlockUpdateEvent extends Event {
    public static final ListenerList LISTENERS = new ListenerList();
    public String what;

    /** Forge adds it. */
    public BlockUpdateEvent() {}

    public BlockUpdateEvent(World world, int x, int y, int z, boolean render) {
        what = x + " " + y + " " + z + " " + render;
    }

    @Override
    public ListenerList getListenerList() {
        return LISTENERS;
    }
}
