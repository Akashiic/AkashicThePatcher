package com.akashic.thepatcher.module.framecost;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import com.akashic.thepatcher.util.BundleLog;

import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

/** Called by the classes FrameCostTransformer edits, and by the three Reflect classes of this mod. */
public final class FrameCosts {

    /** Off only to measure: each method then does what the edited class did. */
    public static volatile boolean enabled = true;

    private static final ClassValue<Method[]> DECLARED = new ClassValue<Method[]>() {
        @Override
        protected Method[] computeValue(Class<?> type) {
            return type.getDeclaredMethods();
        }
    };
    private static final ClassValue<Map<String, Field>> FIELDS = new ClassValue<Map<String, Field>>() {
        @Override
        protected Map<String, Field> computeValue(Class<?> type) {
            final Map<String, Field> fields = new HashMap<String, Field>();
            for (Field field : type.getDeclaredFields()) fields.put(field.getName(), field);
            return fields;
        }
    };
    private static final NoSuchFieldException MISSING = new NoSuchFieldException("not in this class") {
        @Override
        public synchronized Throwable fillInStackTrace() {
            return this;
        }
    };

    /** The callers only read the array and the methods. */
    public static Method[] getDeclaredMethods(Class<?> type) {
        return enabled ? DECLARED.get(type) : type.getDeclaredMethods();
    }

    /** The callers look for several names, in each parent class, and ignore the ones that are not there. */
    public static Field getDeclaredField(Class<?> type, String name) throws NoSuchFieldException {
        if (!enabled) return type.getDeclaredField(name);
        final Field field = FIELDS.get(type).get(name);
        if (field == null) throw MISSING;
        return field;
    }

    private static final Map<String, Object> CLASSES = new ConcurrentHashMap<String, Object>();
    private static final ClassNotFoundException NO_CLASS = new ClassNotFoundException("not in this game") {
        @Override
        public synchronized Throwable fillInStackTrace() {
            return this;
        }
    };

    /** Class.forName for a mod that asks, each frame, whether the class of another one exists. */
    public static Class<?> forName(String name) throws ClassNotFoundException {
        if (!enabled) return Class.forName(name);
        Object found = CLASSES.get(name);
        if (found == null) {
            try {
                found = Class.forName(name);
            } catch (ClassNotFoundException e) {
                found = NO_CLASS;
            }
            CLASSES.put(name, found);
        }
        if (found == NO_CLASS) throw NO_CLASS;
        return (Class<?>) found;
    }

    /** ReflectionHelper.getPrivateValue, which looks the field up again at each call. */
    public static Object getPrivateValue(Class<?> type, Object instance, String[] names) {
        if (enabled) {
            for (String name : names) {
                final Field field = FIELDS.get(type).get(name);
                if (field == null) continue;
                try {
                    field.setAccessible(true);
                    return field.get(instance);
                } catch (IllegalAccessException e) {
                    break;
                }
            }
        }
        return ReflectionHelper.getPrivateValue((Class<Object>) type, instance, names);
    }

    private static final int SETTLED_TICKS = 40;
    /** Entities that had an effect in their last update; one set for each side, since each has its own thread. */
    private static final Set<Object> SERVER_EFFECTS = Collections.newSetFromMap(new WeakHashMap<Object, Boolean>());
    private static final Set<Object> CLIENT_EFFECTS = Collections.newSetFromMap(new WeakHashMap<Object, Boolean>());

    /**
     * Ars Magica 2 takes its seven speed and damage modifiers off each living entity, each tick, when it has none of its
     * effects. There is nothing to take off an entity without any effect now nor in its last update, except one just
     * loaded, which may have been saved with them.
     */
    public static boolean mayHaveBuffs(EntityLivingBase entity) {
        if (!enabled || entity.field_70173_aa < SETTLED_TICKS || entity.field_70170_p == null) return true;
        final Set<Object> effects = entity.field_70170_p.field_72995_K ? CLIENT_EFFECTS : SERVER_EFFECTS;
        if (!entity.func_70651_bq().isEmpty()) {
            effects.add(entity);
            return true;
        }
        return !effects.isEmpty() && effects.remove(entity);
    }

    private FrameCosts() {}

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
}
