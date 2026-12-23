package com.akashic.thepatcher.module.framecost;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizons.angelica.config.AngelicaConfig;
import com.gtnewhorizons.angelica.glsm.GLSMDraws;
import com.gtnewhorizons.angelica.mixins.interfaces.IBatchEligibility;
import com.gtnewhorizons.angelica.rendering.tesr.BatchEligibility;
import com.gtnewhorizons.angelica.rendering.tesr.EntityShadowReplay;
import com.gtnewhorizons.angelica.rendering.tesr.TesrBatchRenderer;
import com.gtnewhorizons.angelica.rendering.tesr.TesrProviderDispatch;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;

/**
 * Angelica draws the model parts of creatures and machines in groups, and keeps the meshes of some of them. It hooks the
 * line of the game that calls each renderer. DragonAPI replaces that very line with a call to its own event, so with
 * both mods Angelica never sees a renderer start, trusts none of them, and each part is one draw. The events of DragonAPI
 * call the renderers from here, with what Angelica does at its hooks around them (MixinTileEntityRendererDispatcher and
 * MixinRenderManager_BatchEligibility of Angelica 2.2.57). The renderers of ALONE looked different in a group; they start
 * as denied, which is what they were with DragonAPI. A renderer that changes which side of the faces is hidden has it put
 * back (see DrawStates).
 */
public final class RendererBatches {

    public static final String DISABLE = "akashic.rendererBatches.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    /** More class names to leave alone, separated by commas. */
    public static final String EXTRA = "akashic.rendererBatches.alone";
    private static final byte UNKNOWN = 0, DENIED = 2;
    private static final Set<String> ALONE = alone();
    private static final boolean SUPPORTED = supported();
    /** Class of the last renderer called, and those the log already names. */
    private static Object current;
    private static final Set<Object> scaled = new HashSet<>();

    private RendererBatches() {}

    private static Set<String> alone() {
        final Set<String> names = new HashSet<>(Arrays.asList(
            // The colors of the rainbow and the shadow of the model come from OpenGL's state.
            "wanion.avaritiaddons.block.chest.RendererAvaritiaddonsChest", "fox.spiteful.avaritia.compat.botania.RenderTileInfinitato",
            "mglucas0123.blocks.trophys.RenderTrophys", "vazkii.botania.client.render.tile.RenderTileSkullOverride",
            "DelirusCrux.Netherlicious.Client.Render.Entity.Monster.RayWarpedRender",
            "fossilsarcheology.client.render.entity.RenderPigBoss", "fossilsarcheology.client.render.entity.RenderDeadAnu",
            // Parts that hide one another, in the order they are drawn.
            "mekanism.client.render.tileentity.RenderLaserAmplifier", "mekanism.client.render.tileentity.RenderLaserTractorBeam",
            "tb.client.render.tile.RenderOverchanter",
            "flaxbeard.thaumicexploration.client.render.TileEntityThinkTankRender",
            "thaumicenergistics.client.render.RenderTileGearbox", "thaumicenergistics.client.render.RenderTileArcaneAssembler",
            "WayofTime.alchemicalWizardry.common.renderer.block.RenderConduit",
            "fossilsarcheology.client.render.tileentity.TileEntityAnubiteStatueRender",
            "blusunrize.immersiveengineering.client.render.TileRenderWallmount",
            "blusunrize.immersiveengineering.client.render.TileRenderWatermill",
            "blusunrize.immersiveengineering.client.render.TileRenderWindmill",
            "blusunrize.immersiveengineering.client.render.TileRenderWindmillAdvanced"));
        names.addAll(Arrays.asList(System.getProperty(EXTRA, "").split(",")));
        return names;
    }

    /** What Angelica knows about a renderer. */
    private static byte state(Object renderer, IBatchEligibility holder) {
        final byte state = holder.angelica$batchState();
        if (state != UNKNOWN || !ALONE.contains(renderer.getClass().getName())) return state;
        holder.angelica$setBatchState(DENIED);
        return DENIED;
    }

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
            final byte state = state(renderer, holder);
            current = renderer.getClass();
            final int faces = DrawStates.save();
            BatchEligibility.begin(state, GLSMDraws.drawCalls);
            try {
                renderer.func_147500_a(tile, x, y, z, partialTicks);
            } finally {
                DrawStates.restore(faces, renderer.getClass());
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
        final byte state = state(renderer, holder);
        current = renderer.getClass();
        final boolean recording = AngelicaConfig.entityShadowReplayEnabled()
            && EntityShadowReplay.beginRenderer(renderer, entity, partialTicks, state);
        final int faces = DrawStates.save();
        BatchEligibility.begin(state, GLSMDraws.drawCalls);
        boolean completed = false;
        try {
            renderer.func_76986_a(entity, x, y, z, yaw, partialTicks);
            completed = true;
        } finally {
            DrawStates.restore(faces, renderer.getClass());
            final byte next = judge(renderer, holder, state);
            if (recording) EntityShadowReplay.endRenderer(completed, next);
        }
    }

    /**
     * The scale to draw a model part with in a group. The game compiles the boxes of a part once, with the scale of its first
     * draw, and later draws reuse that list whatever scale they ask for; a new list comes only when a mod asks for one.
     * Angelica builds the part again at each new scale, so a model that asks for 1 instead of 1/16 grew sixteen times.
     */
    public static float listScale(ModelRenderer part, float scale, Map<?, ?> meshes) {
        if (!(part instanceof PartList)) return scale;
        final PartList list = (PartList) part;
        if (list.akashic$listRenewed()) meshes.remove(part);
        final float first = list.akashic$listScale();
        if (first == scale || first == 0) return scale;
        if (scaled.add(current)) {
            BundleLog.info("Model parts keep the scale of their first draw: " + current + " (" + first + ", asked " + scale + ").");
        }
        return first;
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
