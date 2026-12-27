package net.minecraftforge.event.world;

import cpw.mods.fml.common.eventhandler.Event;

import net.minecraft.world.World;

public class WorldEvent extends Event {
    public final World world;

    public WorldEvent(World world) {
        this.world = world;
    }
}
