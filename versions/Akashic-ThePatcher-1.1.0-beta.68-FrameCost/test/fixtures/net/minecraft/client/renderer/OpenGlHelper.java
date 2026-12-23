package net.minecraft.client.renderer;

import org.lwjgl.opengl.GL11;

/** The brightness of the game, noted down. */
public class OpenGlHelper {
    public static int field_77476_b;

    public static void func_77475_a(int unit, float block, float sky) {
        GL11.light = block + "/" + sky;
    }
}
