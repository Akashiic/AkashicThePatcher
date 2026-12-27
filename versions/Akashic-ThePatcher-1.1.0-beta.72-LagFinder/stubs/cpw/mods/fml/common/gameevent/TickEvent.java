package cpw.mods.fml.common.gameevent;

import net.minecraft.world.World;

public class TickEvent extends cpw.mods.fml.common.eventhandler.Event {
    public enum Phase { START, END }

    public Phase phase;

    public static class ClientTickEvent extends TickEvent {}

    public static class RenderTickEvent extends TickEvent {}

    public static class WorldTickEvent extends TickEvent {
        public World world;
    }
}
