package net.minecraft.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.EntityLivingBase;

public class Minecraft {

    private static final Minecraft GAME = new Minecraft();
    public EntityLivingBase field_71451_h;
    public GuiScreen field_71462_r;
    public WorldClient field_71441_e;

    public static Minecraft func_71410_x() {
        return GAME;
    }
}
