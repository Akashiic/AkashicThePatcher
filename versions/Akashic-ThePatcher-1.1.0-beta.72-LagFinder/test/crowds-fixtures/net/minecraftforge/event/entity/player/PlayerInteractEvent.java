package net.minecraftforge.event.entity.player;

import cpw.mods.fml.common.eventhandler.Event;

import net.minecraft.world.World;

public class PlayerInteractEvent extends Event {
    public final World world;
    public final int x, z;

    public PlayerInteractEvent(World world, int x, int z) {
        this.world = world;
        this.x = x;
        this.z = z;
    }
}
