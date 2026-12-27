package net.minecraft.client;

import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.multiplayer.WorldClient;

public class Minecraft {

    public static Minecraft game;
    public EntityClientPlayerMP field_71439_g;
    public WorldClient field_71441_e;

    public static Minecraft func_71410_x() {
        return game;
    }

    /** The next frame of the game. */
    public com.google.common.util.concurrent.ListenableFuture func_152344_a(Runnable task) {
        task.run();
        return null;
    }
}
