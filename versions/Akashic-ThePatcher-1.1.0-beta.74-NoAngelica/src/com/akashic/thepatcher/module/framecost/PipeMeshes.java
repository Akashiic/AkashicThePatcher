package com.akashic.thepatcher.module.framecost;

import java.util.HashMap;
import java.util.Map;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.DefaultVertexFormat;
import com.gtnewhorizons.angelica.api.tesr.TesrMaterial;
import com.gtnewhorizons.angelica.api.tesr.TesrMeshBuilder;
import com.gtnewhorizons.angelica.api.tesr.TesrMeshCache;
import com.gtnewhorizons.angelica.api.tesr.TesrMeshSink;
import com.gtnewhorizons.angelica.glsm.GLSMCurrentAttribs;
import com.gtnewhorizons.angelica.glsm.GLSMDepthStencilAlpha;
import com.gtnewhorizons.angelica.glsm.hooks.GLSMConfig;
import com.gtnewhorizons.angelica.glsm.states.AlphaState;
import com.gtnewhorizons.angelica.glsm.states.Color4;
import com.gtnewhorizons.angelica.rendering.tesr.TesrBatchRenderer;

import codechicken.lib.colour.ColourRGBA;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.vec.Vector3;
import mekanism.api.gas.GasNetwork;
import mekanism.client.render.ColourTemperature;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.RenderPartTransmitter;
import mekanism.common.FluidNetwork;
import mekanism.common.multipart.PartMechanicalPipe;
import mekanism.common.multipart.PartPressurizedTube;
import mekanism.common.multipart.PartSidedPipe;
import mekanism.common.multipart.PartSidedPipe.ConnectionType;
import mekanism.common.multipart.PartThermodynamicConductor;
import mekanism.common.multipart.PartUniversalCable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;

import org.lwjgl.opengl.GL11;

/**
 * What flows inside the cables, tubes and pipes of Mekanism. Each one was put together again in every frame, side by side,
 * and drawn on its own. The shape depends only on the connections, the icon and, for fluids, the level, so each shape is now
 * one mesh in Angelica's cache of block entity meshes, which draws all the cables of the same shape together. The amount
 * and the temperature are a color for each cable.
 *
 * Only PipeContents calls it, and only with Angelica in the game: without it this class cannot even be loaded.
 */
final class PipeMeshes {

    private static final int CULL_FACE = 2884, FRONT = 1028, BACK = 1029, GREATER = 516;
    /** Shapes noted down before starting over; the meshes nobody draws leave Angelica's cache by themselves. */
    private static final int SHAPES = 4096;

    private static final Map<Shape, Shape> shapes = new HashMap<>();
    private static final AlphaState alpha = new AlphaState();
    /** The same blending as the original, with the alpha test of the pass or without it. */
    private static TesrMaterial tested;
    private static TesrMaterial untested;
    private static Shape probe = new Shape();
    private static boolean supported = true;

    private PipeMeshes() {}

    /** Loads this class, and with it the types of Angelica that it needs. */
    static void load() {}

    /** Which sides a mesh has, in two bits for each: the ConnectionType, or NONE for a side drawn elsewhere. */
    private static final class Shape implements TesrMeshBuilder {
        IIcon icon;
        int sides;
        /** Level of a fluid; -1 for the models of the other contents. */
        int stage;
        boolean ends;
        TesrMaterial material;
        /** Only while the mesh is made. */
        RenderPartTransmitter renderer;
        PartSidedPipe part;

        @Override
        public int hashCode() {
            return (System.identityHashCode(icon) * 31 + sides) * 31 + (ends ? ~stage : stage);
        }

        @Override
        public boolean equals(Object object) {
            if (!(object instanceof Shape)) return false;
            final Shape other = (Shape) object;
            return other.icon == icon && other.sides == sides && other.stage == stage && other.ends == ends
                && other.material == material;
        }

        @Override
        public void angelica$build(TesrMeshSink sink) {
            try {
                if (stage < 0) models(sink);
                else boxes(sink);
            } catch (RuntimeException e) {
                // Angelica has to close its capture; the next frame is drawn as before.
                supported = false;
                BundleLog.warn("Contents of pipes drawn as before: " + e);
            }
        }

        private void models(TesrMeshSink sink) {
            sink.angelica$bucket(DefaultVertexFormat.POSITION_TEXTURE_COLOR, TextureMap.field_110575_b, material);
            CCRenderState.reset();
            final ColourRGBA white = new ColourRGBA(1, 1, 1, 1);
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                if (ends && type(side) == ConnectionType.NONE.ordinal()) continue;
                renderer.renderTransparency(icon, part.getModelForSide(side, true), white);
            }
        }

        private void boxes(TesrMeshSink sink) {
            sink.angelica$bucket(DefaultVertexFormat.POSITION_TEXTURE, TextureMap.field_110575_b, material);
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                if (type(side) == ConnectionType.NORMAL.ordinal()) box(side);
            }
            box(ForgeDirection.UNKNOWN);
        }

        private int type(ForgeDirection side) {
            return sides >> 2 * side.ordinal() & 3;
        }

        /** The box of RenderPartTransmitter.getListAndRender. */
        private void box(ForgeDirection side) {
            final MekanismRenderer.Model3D box = new MekanismRenderer.Model3D();
            box.baseBlock = Blocks.field_150355_j;
            box.setTexture(icon);
            box.setSideRender(side, false);
            box.setSideRender(side.getOpposite(), false);
            final double level = stage / 100.0F * 0.45;
            box.minX = box.minY = box.minZ = 0.265;
            box.maxX = box.maxZ = 0.735;
            box.maxY = 0.265 + level;
            switch (side) {
                case DOWN:
                case UP:
                    box.minX = box.minZ = 0.5 - level / 2.0;
                    box.maxX = box.maxZ = 0.5 + level / 2.0;
                    box.minY = side == ForgeDirection.DOWN ? 0.0 : 0.235 + level;
                    box.maxY = side == ForgeDirection.DOWN ? 0.265 : 1.0;
                    break;
                case NORTH:
                    box.minZ = 0.0;
                    box.maxZ = 0.265;
                    break;
                case SOUTH:
                    box.minZ = 0.735;
                    box.maxZ = 1.0;
                    break;
                case WEST:
                    box.minX = 0.0;
                    box.maxX = 0.265;
                    break;
                case EAST:
                    box.minX = 0.735;
                    box.maxX = 1.0;
                    break;
                default:
                    break;
            }
            MekanismRenderer.renderObject(box);
        }
    }

    /** RenderPartTransmitter.renderContents; false when the original has to run. */
    static boolean cable(RenderPartTransmitter renderer, PartUniversalCable cable, Vector3 at) {
        if (!ready(MekanismRenderer.energyIcon)) return false;
        if (cable.currentPower == 0.0) return true;
        contents(renderer, cable, MekanismRenderer.energyIcon, new ColourRGBA(1, 1, 1, cable.currentPower).rgba(), 15, at);
        return true;
    }

    static boolean conductor(RenderPartTransmitter renderer, PartThermodynamicConductor conductor, Vector3 at) {
        if (!ready(MekanismRenderer.heatIcon)) return false;
        contents(renderer, conductor, MekanismRenderer.heatIcon,
            ColourTemperature.fromTemperature(conductor.temperature, conductor.getBaseColour()).rgba(), 15, at);
        return true;
    }

    static boolean tube(RenderPartTransmitter renderer, PartPressurizedTube tube, Vector3 at) {
        if (!tube.getTransmitter().hasTransmitterNetwork()) return false;
        final GasNetwork network = tube.getTransmitter().getTransmitterNetwork();
        if (network.refGas == null || network.gasScale == 0.0F || !ready(network.refGas.getIcon())) return false;
        contents(renderer, tube, network.refGas.getIcon(), new ColourRGBA(1, 1, 1, tube.currentScale).rgba(), 0, at);
        return true;
    }

    static boolean pipe(RenderPartTransmitter renderer, PartMechanicalPipe pipe, Vector3 at) {
        final FluidNetwork network = pipe.getTransmitter().hasTransmitterNetwork()
            ? pipe.getTransmitter().getTransmitterNetwork() : null;
        final Fluid fluid = network != null ? network.refFluid : pipe.getBuffer() == null ? null : pipe.getBuffer().getFluid();
        if (fluid == null || !ready(fluid.getIcon())) return false;
        final float target = network != null ? network.fluidScale
            : (float) pipe.buffer.getFluidAmount() / pipe.buffer.getCapacity();
        pipe.currentScale = Math.abs(pipe.currentScale - target) > 0.01 ? (12.0F * pipe.currentScale + target) / 13.0F : target;
        final float scale = pipe.currentScale;
        if (!(scale > 0.01)) return true;

        final boolean gas = fluid.isGaseous();
        int normal = 0;
        int ends = 0;
        boolean open = false;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            final ConnectionType type = pipe.getConnectionType(side);
            final int shift = 2 * side.ordinal();
            final boolean end = type == ConnectionType.PUSH || type == ConnectionType.PULL;
            open |= end;
            normal |= (type == ConnectionType.NORMAL ? type : ConnectionType.NONE).ordinal() << shift;
            ends |= (end ? type : ConnectionType.NONE).ordinal() << shift;
        }
        begin(at, fluid.getLuminosity());
        try {
            if (open) draw(renderer, pipe, fluid.getIcon(), ends, -1, true, FRONT, new ColourRGBA(1, 1, 1, scale).rgba());
            final int stage = gas ? 99 : Math.min(99, Math.max(3, (int) (scale * 99.0F)));
            if (gas) GL11.glColor4f(1, 1, 1, scale);
            else GL11.glColor4f((fluid.getColor() >> 16 & 255) / 255F, (fluid.getColor() >> 8 & 255) / 255F, (fluid.getColor() & 255) / 255F, 1);
            draw(renderer, pipe, fluid.getIcon(), normal, stage, false, BACK);
        } finally {
            end();
        }
        GL11.glColor4f(1, 1, 1, 1);
        return true;
    }

    /** Whether a mesh would be drawn like the original now. */
    private static boolean ready(IIcon icon) {
        if (!supported || icon == null) return false;
        try {
            if (tested == null) {
                tested = TesrMaterial.builder().translucent().cutout(0.1F).unlit().stream().build();
                untested = TesrMaterial.builder().translucent().unlit().stream().build();
            }
            return TesrBatchRenderer.INSTANCE.hasActivePass() && GpuMesh.usable() && material() != null;
        } catch (LinkageError e) {
            supported = false;
            BundleLog.info("Contents of pipes drawn as before: no Angelica meshes (" + e + ").");
            return false;
        }
    }

    private static TesrMaterial material() {
        if (!GLSMDepthStencilAlpha.isEffectiveAlphaTestEnabled()) return untested;
        GLSMDepthStencilAlpha.getEffectiveAlphaState(alpha);
        return alpha.getFunction() == GREATER && Math.abs(alpha.getReference() - 0.1F) < 1.0E-4F ? tested : null;
    }

    private static void contents(RenderPartTransmitter renderer, PartSidedPipe part, IIcon icon, int color, int glow, Vector3 at) {
        int sides = 0;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            sides |= part.getConnectionType(side).ordinal() << 2 * side.ordinal();
        }
        begin(at, glow);
        try {
            draw(renderer, part, icon, sides, -1, false, FRONT, color);
        } finally {
            end();
        }
    }

    private static int light;
    private static boolean cull;

    private static void begin(Vector3 at, int glow) {
        light = GLSMConfig.packedLastBrightness();
        cull = GL11.glIsEnabled(CULL_FACE);
        if (!cull) GL11.glEnable(CULL_FACE);
        GL11.glBlendFunc(770, 771);
        Minecraft.func_71410_x().func_110434_K().func_110577_a(TextureMap.field_110575_b);
        if (glow != 0) {
            final float more = glow / 15.0F * 240.0F;
            OpenGlHelper.func_77475_a(OpenGlHelper.field_77476_b, Math.min(more + (light & 0xFFFF), 240.0F),
                Math.min(more + (light >>> 16), 240.0F));
        }
        GL11.glPushMatrix();
        GL11.glTranslated(at.x, at.y, at.z);
    }

    private static void end() {
        GL11.glPopMatrix();
        GL11.glCullFace(BACK);
        if (!cull) GL11.glDisable(CULL_FACE);
        OpenGlHelper.func_77475_a(OpenGlHelper.field_77476_b, light & 0xFFFF, light >>> 16);
    }

    private static void draw(RenderPartTransmitter renderer, PartSidedPipe part, IIcon icon, int sides, int stage, boolean ends,
        int face, int color) {
        final Color4 now = GLSMCurrentAttribs.getColor();
        final float red = now.getRed(), green = now.getGreen(), blue = now.getBlue(), opacity = now.getAlpha();
        GL11.glColor4f((color >>> 24) / 255F, (color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F);
        draw(renderer, part, icon, sides, stage, ends, face);
        GL11.glColor4f(red, green, blue, opacity);
    }

    private static void draw(RenderPartTransmitter renderer, PartSidedPipe part, IIcon icon, int sides, int stage, boolean ends,
        int face) {
        probe.icon = icon;
        probe.sides = sides;
        probe.stage = stage;
        probe.ends = ends;
        probe.material = material();
        Shape shape = shapes.get(probe);
        if (shape == null) {
            if (shapes.size() >= SHAPES) shapes.clear();
            shape = probe;
            probe = new Shape();
            shapes.put(shape, shape);
        }
        shape.renderer = renderer;
        shape.part = part;
        GL11.glCullFace(face);
        try {
            TesrMeshCache.renderCached(shape, shape);
        } finally {
            shape.renderer = null;
            shape.part = null;
        }
    }
}
