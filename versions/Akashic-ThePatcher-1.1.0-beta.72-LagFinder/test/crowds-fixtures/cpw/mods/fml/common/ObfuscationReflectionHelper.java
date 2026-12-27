package cpw.mods.fml.common;

import java.lang.reflect.Field;

public class ObfuscationReflectionHelper {
    public static int calls;

    public static <T, E> void setPrivateValue(Class<? super T> type, T instance, E value, String... names) {
        calls++;
        try {
            final Field field = type.getDeclaredField(names[1]);
            field.setAccessible(true);
            field.set(instance, value);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }
}
