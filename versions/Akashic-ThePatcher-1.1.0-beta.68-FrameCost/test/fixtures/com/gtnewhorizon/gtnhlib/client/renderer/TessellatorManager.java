package com.gtnewhorizon.gtnhlib.client.renderer;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.VertexBufferType;

import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

/** The capture that turns a draw into a buffer, without OpenGL. */
public final class TessellatorManager {
    public static boolean capturing;
    public static boolean fails;
    public static int alive;
    private static DirectTessellator direct;

    public static Tessellator get() {
        return direct == null ? Tessellator.field_78398_a : direct;
    }

    public static boolean isOnMainThread() {
        return true;
    }

    public static boolean isCurrentlyCapturing() {
        return capturing;
    }

    public static boolean shouldInterceptDraw(Tessellator tessellator) {
        return direct != null;
    }

    public static DirectTessellator startCapturingDirect() {
        return direct = new DirectTessellator();
    }

    public static void stopCapturingDirect() {
        if (direct == null) throw new IllegalStateException("Tried to stop capturing when not capturing!");
        direct = null;
    }

    public static IVertexArrayObject stopCapturingDirectToVBO(VertexBufferType type) {
        if (fails) throw new IllegalStateException("no buffer");
        final List<double[]> vertices = direct.captured();
        stopCapturingDirect();
        alive++;
        return (IVertexArrayObject) Proxy.newProxyInstance(TessellatorManager.class.getClassLoader(),
            new Class<?>[] { IVertexArrayObject.class }, new InvocationHandler() {
                @Override
                public Object invoke(Object proxy, Method method, Object[] arguments) {
                    if ("render".equals(method.getName())) GL11.draw(vertices);
                    else if ("delete".equals(method.getName())) alive--;
                    else throw new UnsupportedOperationException(method.getName());
                    return null;
                }
            });
    }
}
