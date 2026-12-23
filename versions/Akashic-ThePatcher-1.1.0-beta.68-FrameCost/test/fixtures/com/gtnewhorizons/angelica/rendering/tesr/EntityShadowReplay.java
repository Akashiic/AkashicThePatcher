package com.gtnewhorizons.angelica.rendering.tesr;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;

public final class EntityShadowReplay {
    public static boolean beginRenderer(Render renderer, Entity entity, float partialTicks, byte state) {
        BatchEligibility.log.add("record " + state);
        return true;
    }

    public static void endRenderer(boolean completed, byte state) {
        BatchEligibility.log.add("/record " + completed + " " + state);
    }
}
