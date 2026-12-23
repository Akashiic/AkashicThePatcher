package com.akashic.thepatcher.module.sampler;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Whether the graphics driver has glColor4f, asked before each text of the HUD (0 yes, 1 no, 2 no context, 3 cannot tell).
 *
 * beta.71: lwjgl3ify answers the question of LWJGL 2 with an exception. It was thrown again each time the HUD was drawn,
 * with the whole list of callers, for the same answer. It is asked once now.
 */
final class LwjglColorCapabilityProbe implements ColorCapabilityProbe {

    private static final Object[] NO_ARGS = new Object[0];

    private final ClassLoader loader;
    private Method getCapabilities;
    private Field colorPointer;
    private Class<?> capabilityClass;
    private boolean lookupAttempted;
    private boolean unsupported;

    LwjglColorCapabilityProbe(ClassLoader loader) {
        this.loader = loader;
    }

    @Override
    public int state() {
        if (unsupported) return 3;
        try {
            if (!lookupAttempted) {
                lookupAttempted = true;
                final Class<?> context = Class.forName("org.lwjgl.opengl.GLContext", false, loader);
                final Method method = context.getMethod("getCapabilities");
                if (!Modifier.isStatic(method.getModifiers()) || method.getReturnType().isPrimitive()) return 3;
                getCapabilities = method;
            }
            if (getCapabilities == null) return 3;
            final Object capabilities = getCapabilities.invoke(null, NO_ARGS);
            if (capabilities == null) return 2;
            if (capabilities.getClass() != capabilityClass) {
                capabilityClass = capabilities.getClass();
                colorPointer = null;
                final Field field = capabilityClass.getDeclaredField("glColor4f");
                if (field.getType() != long.class || Modifier.isStatic(field.getModifiers())) return 3;
                field.setAccessible(true);
                colorPointer = field;
            }
            if (colorPointer == null) return 3;
            return colorPointer.getLong(capabilities) == 0L ? 1 : 0;
        } catch (InvocationTargetException error) {
            final Throwable cause = error.getCause();
            if (cause instanceof VirtualMachineError) throw (VirtualMachineError) cause;
            if (cause instanceof ThreadDeath) throw (ThreadDeath) cause;
            unsupported = cause instanceof UnsupportedOperationException;
            return cause instanceof RuntimeException && "No OpenGL context found in the current thread.".equals(cause.getMessage()) ? 2 : 3;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            return 3;
        }
    }
}
