package net.minecraft.client;

import net.minecraft.client.renderer.texture.TextureManager;

/** The game, as far as its texture manager; the real one needs every library of the client. */
public class Minecraft {
    private static final Minecraft GAME = new Minecraft();
    private final TextureManager textures = new TextureManager(null);

    public static Minecraft func_71410_x() {
        return GAME;
    }

    public TextureManager func_110434_K() {
        return textures;
    }
}
