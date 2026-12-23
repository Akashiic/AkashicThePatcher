package com.akashic.thepatcher.module.framecost;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;

import com.akashic.thepatcher.util.BundleLog;

import journeymap.client.render.backend.DrawLayer;
import journeymap.client.render.backend.DrawLayers;
import journeymap.client.render.backend.LayerSink;
import journeymap.client.render.backend.RenderContext;
import journeymap.client.render.draw.DrawStep;
import journeymap.client.render.draw.DrawUtil;
import journeymap.client.render.map.Renderer;

/**
 * JourneyMap draws each creature of the minimap in three draws of one square: the icon, the ring behind it and the one
 * in front. With fifty animals around that is 150 draws a frame, each with its own matrix, texture and blend changes.
 * The ring is the same texture for all of them. Here the squares that follow each other with the same texture go in one
 * draw, at the same height each had, in the same order. Names, players and the full screen map are drawn as before.
 */
public final class MinimapBatch {

    public static final String DISABLE = "akashic.minimapBatch.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final String CONTEXT = "journeymap.client.render.backend.mc17.Mc17RenderContext";
    private static final MethodHandle ACTIVE = active();
    private static final int KEPT = 256;

    /** Client thread only. True while a creature of the minimap is drawn into the open layer. */
    private static boolean batching;
    private static double height;
    private static final double[] SAVED = new double[8];
    private static int depth;

    private static final int[] TEXTURES = new int[KEPT];
    private static final DrawLayer[] LAYERS = new DrawLayer[KEPT];
    private static LayerSink sink;

    private MinimapBatch() {}

    private static MethodHandle active() {
        try {
            final Field field = Class.forName(CONTEXT, false, MinimapBatch.class.getClassLoader())
                .getDeclaredField("activeLayer");
            field.setAccessible(true);
            return MethodHandles.lookup().unreflectGetter(field)
                .asType(java.lang.invoke.MethodType.methodType(Object.class));
        } catch (ReflectiveOperationException | RuntimeException e) {
            BundleLog.warn("Minimap icons left one by one: " + e);
            return null;
        }
    }

    // Called by MiniMap.drawOnMapEntities, once for each creature and pass: push, height, draw, pop.

    public static void stepPush(RenderContext context) {
        height = 0;
    }

    public static void stepHeight(RenderContext context, double x, double y, double z) {
        height = z;
    }

    public static void step(DrawStep step, RenderContext context, DrawStep.Pass pass, double x, double y,
        Renderer renderer, double font, double rotation) {
        if (enabled && ACTIVE != null && pass.ordinal() <= DrawStep.Pass.PostObject.ordinal()) {
            final double before = DrawUtil.zLevel;
            batching = true;
            depth = 0;
            DrawUtil.zLevel = before + height;
            try {
                step.draw(context, pass, x, y, renderer, font, rotation);
            } finally {
                batching = false;
                DrawUtil.zLevel = before;
            }
            return;
        }
        context.flushLayers();
        context.pushPose();
        context.translate(0, 0, height);
        step.draw(context, pass, x, y, renderer, font, rotation);
        context.popPose();
    }

    public static void stepPop(RenderContext context) {}

    // Called by DrawEntityStep.drawCreature.

    public static void push(RenderContext context) {
        if (batching) SAVED[depth++] = DrawUtil.zLevel;
        else context.pushPose();
    }

    public static void translate(RenderContext context, double x, double y, double z) {
        if (batching) DrawUtil.zLevel += z;
        else context.translate(x, y, z);
    }

    public static void pop(RenderContext context) {
        if (batching) DrawUtil.zLevel = SAVED[--depth];
        else context.popPose();
    }

    public static void flush(RenderContext context) {
        if (!batching) context.flushLayers();
    }

    /** A layer only holds the number of its texture, so one object can serve all the draws with it. */
    public static DrawLayer icon(DrawLayers layers, int texture) {
        if (!batching) return layers.icon(texture);
        final int slot = texture & KEPT - 1;
        if (LAYERS[slot] == null || TEXTURES[slot] != texture) {
            LAYERS[slot] = layers.icon(texture);
            TEXTURES[slot] = texture;
        }
        return LAYERS[slot];
    }

    public static LayerSink layer(RenderContext context, DrawLayer layer) {
        if (batching && sink != null && isOpen(layer)) return sink;
        final LayerSink opened = context.layer(layer);
        if (batching) sink = opened;
        return opened;
    }

    private static boolean isOpen(DrawLayer layer) {
        try {
            return (Object) ACTIVE.invokeExact() == layer;
        } catch (Throwable e) {
            enabled = false;
            return false;
        }
    }
}
