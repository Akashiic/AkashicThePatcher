package Reika.DragonAPI.Instantiable.Event.Client;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.ListenerList;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

public class LightVisualBrightnessEvent extends Event {
    public static final ListenerList LISTENERS = new ListenerList();
    public float brightness;

    /** Forge adds it. */
    public LightVisualBrightnessEvent() {}

    public LightVisualBrightnessEvent(World world, int light) {
        brightness = world.field_73011_w.field_76573_f[light];
    }

    @Override
    public ListenerList getListenerList() {
        return LISTENERS;
    }

    public static float fire(World world, int x, int y, int z) {
        final int light = world.func_72957_l(x, y, z);
        final LightVisualBrightnessEvent evt = new LightVisualBrightnessEvent(world, light);
        MinecraftForge.EVENT_BUS.post(evt);
        return evt.brightness;
    }

    public static int fireMixed(int orig, IBlockAccess world, int x, int y, int z, int sky, int block) {
        final LightMixedBrightnessEvent evt = new LightMixedBrightnessEvent(orig);
        MinecraftForge.EVENT_BUS.post(evt);
        return evt.value;
    }

    public static class LightMixedBrightnessEvent extends Event {
        public static final ListenerList LISTENERS = new ListenerList();
        public int value;

        /** Forge adds it. */
        public LightMixedBrightnessEvent() {}

        public LightMixedBrightnessEvent(int orig) {
            value = orig;
        }

        @Override
        public ListenerList getListenerList() {
            return LISTENERS;
        }
    }
}
