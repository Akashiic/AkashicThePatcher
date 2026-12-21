import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Optional;

import net.minecraft.launchwrapper.IClassTransformer;

/**
 * beta.56 gates, run with -Xverify:all on Java 8 and on Java 21.
 *
 *   Beta56Gate stitch <beta56.jar> <expected isEnabled>
 *       loads the patched StitchLayoutCache from the JAR (JVM verifier) and checks isEnabled() for the current JVM and
 *       system properties.
 *   Beta56Gate journeymap <dfu-old classes> <dfu-new classes> <Jm12NbtOps stub classes>
 *       with the beta.56 classes on the class path: the unpatched stub throws AbstractMethodError on the new DFU (the
 *       bug); patched, getBooleanValue answers like the old default on both DFU shapes; a second pass and the
 *       kill-switch leave the bytes as they are.
 */
public final class Beta56Gate {

    static final String JM = "journeymap.common.nbt.Jm12NbtOps";
    static final String TRANSFORMER = "com.akashic.thepatcher.module.java21.JourneyMapBooleanOpsTransformer";

    public static void main(String[] args) throws Exception {
        if ("stitch".equals(args[0])) {
            stitch(new File(args[1]), Boolean.parseBoolean(args[2]));
        } else if ("journeymap".equals(args[0])) {
            journeyMap(new File(args[1]), new File(args[2]), new File(args[3]));
        } else {
            throw new IllegalArgumentException(args[0]);
        }
    }

    static void stitch(File jar, boolean expected) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] {jar.toURI().toURL()}, Beta56Gate.class.getClassLoader())) {
            final Class<?> cache = Class.forName("dev.akashic.asynciconcompat.cache.StitchLayoutCache", true, loader);
            final Method enabled = cache.getDeclaredMethod("isEnabled");
            enabled.setAccessible(true);
            final boolean actual = (Boolean) enabled.invoke(null);
            check(actual == expected, "isEnabled=" + actual + " expected " + expected);
            System.out.println("BETA56_STITCH PASS java=" + System.getProperty("java.specification.version")
                + " isEnabled=" + actual);
        }
    }

    static void journeyMap(File dfuOld, File dfuNew, File stubs) throws Exception {
        final byte[] original = Files.readAllBytes(new File(stubs, "journeymap/common/nbt/Jm12NbtOps.class").toPath());
        final IClassTransformer transformer = (IClassTransformer) Class.forName(TRANSFORMER).newInstance();
        check(transformer.transform("x.Other", "x.Other", original) == original, "touched another class");
        final byte[] patched = transformer.transform(JM, JM, original);
        check(patched != original && !Arrays.equals(patched, original), "Jm12NbtOps not patched");
        check(Arrays.equals(transformer.transform(JM, JM, patched), patched), "second pass changed the class");

        // The bug: the class as JourneyMap ships it, against GTNHLib's DataFixerUpper.
        try {
            call(dfuNew, original, 1);
            throw new AssertionError("expected AbstractMethodError with the unpatched class");
        } catch (AbstractMethodError expected) {
            System.out.println("BETA56_JM unpatched on new DFU: AbstractMethodError (bug reproduced)");
        }
        for (File dfu : new File[] {dfuNew, dfuOld}) {
            check(Boolean.TRUE.equals(value(call(dfu, patched, 1))), "1 should be true");
            check(Boolean.TRUE.equals(value(call(dfu, patched, (byte) -3))), "-3 should be true");
            check(Boolean.FALSE.equals(value(call(dfu, patched, 0))), "0 should be false");
            check(value(call(dfu, patched, "text")) == null, "a string should be an error");
            System.out.println("BETA56_JM patched on " + dfu.getName() + ": true/false/error PASS");
        }

        System.setProperty("akashic.journeyMapBooleanOps.disable", "true");
        try {
            check(transformer.transform(JM, JM, original) == original, "kill-switch ignored");
        } finally {
            System.clearProperty("akashic.journeyMapBooleanOps.disable");
        }
        System.out.println("BETA56_JOURNEYMAP PASS java=" + System.getProperty("java.specification.version"));
    }

    /** Defines DataResult/DynamicOps from dfu and the given Jm12NbtOps bytes in a fresh loader; calls getBooleanValue. */
    static Object call(File dfu, final byte[] jmBytes, Object input) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] {dfu.toURI().toURL()}, Beta56Gate.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                synchronized (getClassLoadingLock(name)) {
                    Class<?> c = findLoadedClass(name);
                    if (c == null && JM.equals(name)) {
                        c = defineClass(name, jmBytes, 0, jmBytes.length);
                    } else if (c == null && name.startsWith("com.mojang.")) {
                        c = findClass(name);
                    }
                    return c != null ? c : super.loadClass(name, resolve);
                }
            }
        }) {
            final Class<?> ops = Class.forName(JM, true, loader);
            final Class<?> dynamicOps = Class.forName("com.mojang.serialization.DynamicOps", false, loader);
            final Object instance = ops.getField("INSTANCE").get(null);
            try {
                return dynamicOps.getMethod("getBooleanValue", Object.class).invoke(instance, input);
            } catch (java.lang.reflect.InvocationTargetException failed) {
                if (failed.getCause() instanceof Error) throw (Error) failed.getCause();
                throw failed;
            }
        }
    }

    /** The success value of a DataResult, or null for an error. */
    static Object value(Object dataResult) throws Exception {
        final Method result = dataResult.getClass().getMethod("result");
        result.setAccessible(true);
        final Optional<?> value = (Optional<?>) result.invoke(dataResult);
        return value.isPresent() ? value.get() : null;
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private Beta56Gate() {}
}
