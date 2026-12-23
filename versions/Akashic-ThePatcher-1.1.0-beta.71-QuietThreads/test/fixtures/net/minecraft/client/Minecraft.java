package net.minecraft.client;

import net.minecraft.client.settings.GameSettings;

/** What TextureUtil asks the game: whether the picture is for red and blue glasses. */
public class Minecraft {
    private static final Minecraft GAME = new Minecraft();
    public GameSettings field_71474_y = new GameSettings();

    public static Minecraft func_71410_x() {
        return GAME;
    }
}
