import com.gtnewhorizon.gtnhlib.eventbus.EventBusSubscriber;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Asks ClassVault's own "keep this class?" about a class with GTNHLib's annotation and one without it.
 *
 * args[0]: "fixed" (the annotated class must be left to the transformers) or "bug" (beta.64: it was kept).
 */
public final class NotedGate {
    @EventBusSubscriber
    static final class Handler {
    }

    static final class Plain {
    }

    public static void main(String[] args) throws Exception {
        final Class<?> vault = Class.forName("com.akashic.thepatcher.module.startupspeed.ClassVault");
        final Class<?> record = Class.forName(vault.getName() + "$Record");
        final Constructor<?> newRecord = record.getDeclaredConstructor(String.class, String.class, byte[].class, byte[].class);
        newRecord.setAccessible(true);
        final Method lasting = vault.getDeclaredMethod("lasting", record);
        lasting.setAccessible(true);
        // lasting() needs no more than the loader, and only for classes that a transformer added a name to.
        final Object unsafe = unsafe();
        final Object instance = unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, vault);

        final boolean handler = keep(lasting, instance, newRecord, Handler.class);
        final boolean plain = keep(lasting, instance, newRecord, Plain.class);
        final boolean expected = args[0].equals("bug");
        if (handler != expected || !plain) {
            throw new AssertionError("kept: handler=" + handler + " plain=" + plain);
        }
        System.out.println("NOTED_GATE PASS " + args[0] + " kept: handler=" + handler + " plain=" + plain);
    }

    private static boolean keep(Method lasting, Object vault, Constructor<?> record, Class<?> type) throws Exception {
        final byte[] bytes;
        try (InputStream in = NotedGate.class.getResourceAsStream("/" + type.getName() + ".class")) {
            bytes = in.readAllBytes();
        }
        return (Boolean) lasting.invoke(vault, record.newInstance(type.getName(), type.getName(), bytes, bytes));
    }

    private static Object unsafe() throws Exception {
        final Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return field.get(null);
    }
}
