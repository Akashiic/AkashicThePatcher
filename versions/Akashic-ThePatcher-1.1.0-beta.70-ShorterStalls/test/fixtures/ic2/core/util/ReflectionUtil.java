package ic2.core.util;

import java.lang.reflect.Field;

/** As in IndustrialCraft 2 (experimental 2.2). */
public class ReflectionUtil {
    public static int lookups;

    public static Field getFieldRecursive(Class<?> clazz, String fieldName) {
        lookups++;
        Field field = null;
        do {
            try {
                field = clazz.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        } while (field == null && clazz != null);
        return field;
    }
}
