package com.akashic.thepatcher.module.framecost;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.item.ItemStack;

/** Called by the classes FrameCostTransformer edits. */
public final class FrameCosts {

    /** Off only to measure: each method then does what the edited class did. */
    public static volatile boolean enabled = true;

    private static final ClassValue<Method[]> PUBLIC = new ClassValue<Method[]>() {
        @Override
        protected Method[] computeValue(Class<?> type) {
            return type.getMethods();
        }
    };
    private static final ClassValue<Method[]> DECLARED = new ClassValue<Method[]>() {
        @Override
        protected Method[] computeValue(Class<?> type) {
            return type.getDeclaredMethods();
        }
    };
    private FrameCosts() {}

    /** The callers only read the array and the methods. */
    public static Method[] getMethods(Class<?> type) {
        return enabled ? PUBLIC.get(type) : type.getMethods();
    }

    public static Method[] getDeclaredMethods(Class<?> type) {
        return enabled ? DECLARED.get(type) : type.getDeclaredMethods();
    }

    private static final String COMPAT = "airburn.am2playground.preloader.IndependentCompatibilityTransform";
    private static final String HELPER = "airburn.am2playground.utils.helpers.PGContingencyTypesHelper";
    private static MethodHandle contingency;
    private static MethodHandle filtered;

    /**
     * AM2 PlayGround's filterBlockedTickContingency: nothing for an entity without that kind of contingency spell, which
     * is nearly every entity; the original for the rest.
     */
    public static ItemStack tickContingency(Object properties, Object kind) throws Throwable {
        if (properties == null) return null;
        if (filtered == null) bindContingency(properties, kind);
        if (enabled && contingency != null && (Object) contingency.invokeExact(properties, kind) == null) return null;
        return (ItemStack) filtered.invokeExact(properties, kind);
    }

    private static synchronized void bindContingency(Object properties, Object kind) throws Throwable {
        if (filtered != null) return;
        final ClassLoader game = properties.getClass().getClassLoader();
        final MethodHandles.Lookup lookup = MethodHandles.lookup();
        try {
            for (Method method : Class.forName(HELPER, true, game).getMethods()) {
                if (!method.getName().equals("getIfHasContingency") || method.getParameterTypes().length != 2) continue;
                contingency = lookup.unreflect(method)
                    .asType(MethodType.methodType(Object.class, Object.class, Object.class));
            }
        } catch (ReflectiveOperationException e) {
            BundleLog.warn("AM2 PlayGround contingency lookup left as it was: " + e);
        }
        filtered = lookup.findStatic(Class.forName(COMPAT, true, game), "filterBlockedTickContingency",
            MethodType.methodType(ItemStack.class, Object.class, Object.class));
    }

    /** The text of the UUID, or one no entity has while there is nothing to compare it with. */
    public static String key(UUID id, Map<?, ?> slowed) {
        return enabled && slowed.isEmpty() ? "" : id.toString();
    }

    private static volatile long timeCommandAt;
    private static volatile Thread timeCommandThread;

    /** The /time command starts. */
    public static void timeCommand() {
        timeCommandThread = Thread.currentThread();
        timeCommandAt = System.nanoTime();
    }

    /** Is the /time command among the last calls? The stack is read only right after that command started here. */
    public static boolean calledByTimeCommand(SecurityManager unused, Class<?> command) {
        if (timeCommandThread != Thread.currentThread()) return false;
        if (System.nanoTime() - timeCommandAt > 5000000000L) {
            timeCommandThread = null;
            return false;
        }
        final StackTraceElement[] stack = new Throwable().getStackTrace();
        for (int i = 2; i < Math.min(stack.length, 7); i++) {
            if (stack[i].getClassName().equals(command.getName())) return true;
        }
        return false;
    }
}
