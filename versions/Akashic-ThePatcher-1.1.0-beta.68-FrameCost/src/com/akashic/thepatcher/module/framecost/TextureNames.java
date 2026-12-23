package com.akashic.thepatcher.module.framecost;

import java.util.Arrays;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizons.angelica.rendering.tesr.ModelPartBatcher;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

/**
 * Names for the textures DragonAPI binds by number. Angelica groups the model parts of a renderer by the name of their
 * texture, which it learns from the texture manager of the game. DragonAPI loads the pictures of RotaryCraft, ReactorCraft,
 * ElectriCraft and ChromatiCraft itself and binds them straight in OpenGL, so Angelica found no name and drew each part of
 * those machines alone. Here each number gets a name in the texture manager, where Angelica's draws look it up again.
 */
public final class TextureNames {

    public static final String DISABLE = "akashic.textureNames.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    /** Name of each texture, by its number in OpenGL. */
    private static ResourceLocation[] names = new ResourceLocation[1024];

    private TextureNames() {}

    /** Called just before DragonAPI binds a texture of the game's unit. */
    public static void bound(int texture) {
        if (!enabled || texture <= 0) return;
        try {
            ModelPartBatcher.onTextureBind(name(texture), texture);
        } catch (LinkageError e) {
            enabled = false;
            BundleLog.info("The textures of DragonAPI keep no name (" + e + ").");
        }
    }

    private static ResourceLocation name(int texture) {
        if (texture >= names.length) names = Arrays.copyOf(names, Math.max(texture + 1, names.length * 2));
        ResourceLocation name = names[texture];
        if (name == null) {
            names[texture] = name = new ResourceLocation("akashic", "dragonapi/" + texture);
            Minecraft.func_71410_x().func_110434_K().func_110579_a(name, new Numbered(texture));
        }
        return name;
    }

    /** A texture that DragonAPI loaded, and that only DragonAPI deletes. */
    private static final class Numbered extends AbstractTexture {
        Numbered(int texture) {
            field_110553_a = texture;
        }

        @Override
        public void func_110551_a(IResourceManager resources) {}
    }
}
