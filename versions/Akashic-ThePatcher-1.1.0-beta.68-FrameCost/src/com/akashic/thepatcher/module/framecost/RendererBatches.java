package com.akashic.thepatcher.module.framecost;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizons.angelica.config.AngelicaConfig;
import com.gtnewhorizons.angelica.glsm.GLSMDraws;
import com.gtnewhorizons.angelica.mixins.interfaces.IBatchEligibility;
import com.gtnewhorizons.angelica.rendering.tesr.BatchEligibility;
import com.gtnewhorizons.angelica.rendering.tesr.EntityShadowReplay;
import com.gtnewhorizons.angelica.rendering.tesr.TesrBatchRenderer;
import com.gtnewhorizons.angelica.rendering.tesr.TesrProviderDispatch;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;

/**
 * Angelica draws the model parts of creatures and machines in groups, and keeps the meshes of some of them. It hooks the
 * line of the game that calls each renderer. DragonAPI replaces that very line with a call to its own event, so with
 * both mods Angelica never sees a renderer start, trusts none of them, and each part is one draw. The events of DragonAPI
 * call the renderers from here, with what Angelica does at its hooks around them (MixinTileEntityRendererDispatcher and
 * MixinRenderManager_BatchEligibility of Angelica 2.2.57).
 */
public final class RendererBatches {

    public static final String DISABLE = "akashic.rendererBatches.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final boolean SUPPORTED = supported();

    private RendererBatches() {}

    private static boolean supported() {
        try {
            return IBatchEligibility.class.isAssignableFrom(TileEntitySpecialRenderer.class)
                && IBatchEligibility.class.isAssignableFrom(Render.class) && TesrBatchRenderer.INSTANCE != null
                && !BatchEligibility.batchingAllowed();
        } catch (LinkageError e) {
            BundleLog.info("Renderers are called without Angelica's batches (" + e + ").");
            return false;
        }
    }

    /** In the place of TileEntitySpecialRenderer.renderTileEntityAt in DragonAPI's TileEntityRenderEvent. */
    public static void tile(TileEntitySpecialRenderer renderer, TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!enabled || !SUPPORTED) {
            renderer.func_147500_a(tile, x, y, z, partialTicks);
            return;
        }
        TesrBatchRenderer.INSTANCE.beginScope();
        try {
            if (AngelicaConfig.enableTESRProviderDispatch && TesrProviderDispatch.tryRender(renderer, tile, x, y, z)) return;
            if (!AngelicaConfig.enableEntityBatching) {
                renderer.func_147500_a(tile, x, y, z, partialTicks);
                return;
            }
            final IBatchEligibility holder = (IBatchEligibility) renderer;
            final byte state = holder.angelica$batchState();
            BatchEligibility.begin(state, GLSMDraws.drawCalls);
            try {
                renderer.func_147500_a(tile, x, y, z, partialTicks);
            } finally {
                judge(renderer, holder, state);
            }
        } finally {
            TesrBatchRenderer.INSTANCE.endScope();
        }
    }

    /** In the place of Render.doRender in DragonAPI's EntityRenderEvent. */
    public static void entity(Render renderer, Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        if (!enabled || !SUPPORTED) {
            renderer.func_76986_a(entity, x, y, z, yaw, partialTicks);
            return;
        }
        final IBatchEligibility holder = (IBatchEligibility) renderer;
        final byte state = holder.angelica$batchState();
        final boolean recording = AngelicaConfig.entityShadowReplayEnabled()
            && EntityShadowReplay.beginRenderer(renderer, entity, partialTicks, state);
        BatchEligibility.begin(state, GLSMDraws.drawCalls);
        boolean completed = false;
        try {
            renderer.func_76986_a(entity, x, y, z, yaw, partialTicks);
            completed = true;
        } finally {
            final byte next = judge(renderer, holder, state);
            if (recording) EntityShadowReplay.endRenderer(completed, next);
        }
    }

    private static byte judge(Object renderer, IBatchEligibility holder, byte state) {
        final byte next = BatchEligibility.end(state, GLSMDraws.drawCalls);
        if (next != state) {
            holder.angelica$setBatchState(next);
            BatchEligibility.onStateChange(renderer, next);
        }
        return next;
    }
}
