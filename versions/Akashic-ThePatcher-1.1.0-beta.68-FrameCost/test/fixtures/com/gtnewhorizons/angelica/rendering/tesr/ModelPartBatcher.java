package com.gtnewhorizons.angelica.rendering.tesr;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.util.ResourceLocation;

/** The part of Angelica's class that keeps one mesh for each model part and the name of the last texture. */
public final class ModelPartBatcher {
    private final Reference2ObjectOpenHashMap<ModelRenderer, float[]> templates = new Reference2ObjectOpenHashMap<>();
    /** Scale of the last part, and meshes built so far. */
    public float drawn;
    public int built;

    public static ResourceLocation name;
    public static int texture;

    public static void onTextureBind(ResourceLocation location, int glId) {
        name = location;
        texture = glId;
    }

    public boolean partDraw(ModelRenderer part, float scale) {
        return queuePart(part, scale, null);
    }

    private boolean queuePart(ModelRenderer part, float scale, Object builder) {
        float[] mesh = templates.get(part);
        if (mesh == null || mesh[0] != scale) {
            built++;
            templates.put(part, mesh = new float[] {scale});
        }
        drawn = mesh[0];
        return true;
    }
}
