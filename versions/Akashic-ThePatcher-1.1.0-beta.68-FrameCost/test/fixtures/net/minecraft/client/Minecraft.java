package net.minecraft.client;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

/** The game, as far as its texture manager; the real one needs every library of the client. */
public class Minecraft {
    private static final Minecraft GAME = new Minecraft();
    private final TextureManager textures = new TextureManager(null) {
        @Override
        public void func_110577_a(ResourceLocation texture) {}
    };

    public static Minecraft func_71410_x() {
        return GAME;
    }

    public TextureManager func_110434_K() {
        return textures;
    }
}
