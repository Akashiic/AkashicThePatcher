package cpw.mods.fml.common.gameevent;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.relauncher.Side;

import net.minecraft.world.World;

public class TickEvent extends Event {
    public enum Phase { START, END }

    public final Side side = Side.SERVER;
    public final Phase phase;

    public TickEvent(Phase phase) {
        this.phase = phase;
    }

    public static class WorldTickEvent extends TickEvent {
        public final World world;

        public WorldTickEvent(Phase phase, World world) {
            super(phase);
            this.world = world;
        }
    }
}
