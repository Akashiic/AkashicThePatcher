package com.akashic.thepatcher.module.stalls;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import ic2.core.util.ReflectionUtil;

/**
 * IndustrialCraft names the fields of a machine in each update it sends, and looks each one up from the class of the machine
 * to its parents, with an exception for every class that does not have it. The answer never changes, so it is kept.
 */
public final class FieldLookups {

    public static final String DISABLE = "akashic.fieldLookups.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final ClassValue<Map<String, Field>> KNOWN = new ClassValue<Map<String, Field>>() {
        @Override
        protected Map<String, Field> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    private FieldLookups() {}

    /** In the place of ReflectionUtil.getFieldRecursive. */
    public static Field find(Class<?> type, String name) {
        if (!enabled || type == null || name == null) return ReflectionUtil.akashic$original(type, name);
        final Map<String, Field> known = KNOWN.get(type);
        Field field = known.get(name);
        if (field == null) {
            field = ReflectionUtil.akashic$original(type, name);
            // A name comes from the network: only the ones that exist are kept.
            if (field != null) known.put(name, field);
        }
        return field;
    }
}
