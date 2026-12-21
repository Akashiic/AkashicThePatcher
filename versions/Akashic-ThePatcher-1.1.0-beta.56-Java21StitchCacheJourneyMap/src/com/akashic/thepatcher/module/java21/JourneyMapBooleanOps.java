package com.akashic.thepatcher.module.java21;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Runtime half of the JourneyMap DynamicOps fix (beta.56): the body of the getBooleanValue(Object) that
 * {@link JourneyMapBooleanOpsTransformer} adds to journeymap.common.nbt.Jm12NbtOps.
 *
 * It does what DataFixerUpper's old default method did (getNumberValue(input), then number.byteValue() != 0), through
 * reflection on the DataResult class the ops object sees, so it works with both DataResult shapes on a TEOF client:
 * JourneyMap 6.0.2's embedded DFU (error(String)) and GTNHLib's DataFixerUpper-J8 10.x (error(Supplier)).
 */
public final class JourneyMapBooleanOps {

    static final String DATA_RESULT = "com.mojang.serialization.DataResult";
    static final String NOT_BOOLEAN = "Not a boolean";

    /** Jm12NbtOps.getBooleanValue(input): returns a com.mojang.serialization.DataResult of Boolean. */
    public static Object getBooleanValue(Object ops, Object input) {
        try {
            return booleanValue(ops, input);
        } catch (java.lang.reflect.InvocationTargetException failed) {
            final Throwable cause = failed.getCause();
            if (cause instanceof RuntimeException) throw (RuntimeException) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new IllegalStateException(cause);
        } catch (ReflectiveOperationException unexpected) {
            throw new IllegalStateException("JourneyMap getBooleanValue fix: unexpected DataFixerUpper shape", unexpected);
        }
    }

    static Object booleanValue(Object ops, Object input) throws ReflectiveOperationException {
        final Object numberResult = find(ops.getClass(), "getNumberValue", Object.class).invoke(ops, input);
        final Class<?> dataResult = Class.forName(DATA_RESULT, false, ops.getClass().getClassLoader());
        final Optional<?> number = (Optional<?>) dataResult.getMethod("result").invoke(numberResult);
        if (number.isPresent() && number.get() instanceof Number) {
            final boolean value = ((Number) number.get()).byteValue() != 0;
            return dataResult.getMethod("success", Object.class).invoke(null, Boolean.valueOf(value));
        }
        return error(dataResult);
    }

    static Object error(Class<?> dataResult) throws ReflectiveOperationException {
        try {
            final Supplier<String> message = () -> NOT_BOOLEAN;
            return dataResult.getMethod("error", Supplier.class).invoke(null, message);
        } catch (NoSuchMethodException oldDfu) {
            return dataResult.getMethod("error", String.class).invoke(null, NOT_BOOLEAN);
        }
    }

    /** Public method of the ops class (or a superclass) taking one argument of the given erased type. */
    static Method find(Class<?> type, String name, Class<?> parameter) throws NoSuchMethodException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                final Method method = c.getDeclaredMethod(name, parameter);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException next) {
                // keep looking up the hierarchy
            }
        }
        return type.getMethod(name, parameter);
    }

    private JourneyMapBooleanOps() {}
}
