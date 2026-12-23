package com.akashic.thepatcher.module.framecost;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizon.gtnhlib.client.renderer.TessellatorManager;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.VertexBufferType;
import com.gtnewhorizons.angelica.glsm.DisplayListManager;

import net.minecraft.client.renderer.Tessellator;

/**
 * Geometry that is the same in every frame, kept on the graphics card with the buffers GTNHLib already uses for whole
 * OBJ models. The vertices keep the attributes that the Tessellator would send (texture, color, normal only when set),
 * so everything else comes from the current GL state, as in the original draw.
 */
final class GpuMesh {

    private static final MethodHandle OFFSET_X = getter("field_78408_v", double.class);
    private static final MethodHandle OFFSET_Y = getter("field_78407_w", double.class);
    private static final MethodHandle OFFSET_Z = getter("field_78417_x", double.class);
    private static final MethodHandle DRAWING = getter("field_78415_z", boolean.class);
    private static final boolean SUPPORTED = supported();

    private GpuMesh() {}

    /** Writes the vertices, startDrawing included and draw left out. */
    interface Shape {
        void write(Tessellator tessellator);
    }

    private static MethodHandle getter(String name, Class<?> type) {
        try {
            final Field field = Tessellator.class.getDeclaredField(name);
            field.setAccessible(true);
            return MethodHandles.lookup().unreflectGetter(field).asType(MethodType.methodType(type, Tessellator.class));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static boolean supported() {
        if (OFFSET_X == null || OFFSET_Y == null || OFFSET_Z == null || DRAWING == null) return false;
        try {
            DisplayListManager.isRecording();
            TessellatorManager.isCurrentlyCapturing();
            return VertexBufferType.IMMUTABLE != null;
        } catch (LinkageError e) {
            BundleLog.info("Fixed models are drawn as before: no Angelica buffers (" + e + ").");
            return false;
        }
    }

    /**
     * Whether a buffer would draw the same as the Tessellator now: not while a display list or a capture is being made,
     * and not with a Tessellator that is in use or moved.
     */
    static boolean usable() {
        if (!SUPPORTED || !TessellatorManager.isOnMainThread() || TessellatorManager.isCurrentlyCapturing()
            || DisplayListManager.isRecording()) return false;
        final Tessellator current = TessellatorManager.get();
        if (current.getClass() != Tessellator.class || TessellatorManager.shouldInterceptDraw(current)) return false;
        try {
            return !(boolean) DRAWING.invokeExact(current) && (double) OFFSET_X.invokeExact(current) == 0
                && (double) OFFSET_Y.invokeExact(current) == 0 && (double) OFFSET_Z.invokeExact(current) == 0;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Only after usable(). */
    static IVertexArrayObject build(Shape shape) {
        final Tessellator capture = TessellatorManager.startCapturingDirect();
        boolean done = false;
        try {
            shape.write(capture);
            final IVertexArrayObject mesh = TessellatorManager.stopCapturingDirectToVBO(VertexBufferType.IMMUTABLE);
            done = true;
            return mesh;
        } finally {
            if (!done) TessellatorManager.stopCapturingDirect();
        }
    }
}
