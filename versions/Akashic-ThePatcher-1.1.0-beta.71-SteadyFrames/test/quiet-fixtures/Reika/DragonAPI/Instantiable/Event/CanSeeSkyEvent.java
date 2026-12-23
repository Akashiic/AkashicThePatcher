package Reika.DragonAPI.Instantiable.Event;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.ListenerList;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;

public class CanSeeSkyEvent extends Event {
    public static final ListenerList LISTENERS = new ListenerList();
    public World world;
    public int x, y, z;

    /** Forge adds it. */
    public CanSeeSkyEvent() {}

    public CanSeeSkyEvent(Chunk c, int x, int y, int z) {
        world = c.field_76637_e;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public ListenerList getListenerList() {
        return LISTENERS;
    }

    public static boolean fire(Chunk c, int x, int y, int z) {
        final CanSeeSkyEvent evt = new CanSeeSkyEvent(c, x + (c.field_76635_g << 4), y, z + (c.field_76647_h << 4));
        MinecraftForge.EVENT_BUS.post(evt);
        return evt.result != null ? evt.result : defaultResult(c, x, y, z);
    }

    private static boolean defaultResult(Chunk c, int x, int y, int z) {
        return y >= c.field_76634_f[z << 4 | x];
    }
}
