package com.gtnewhorizon.gtnhlib.bytebuf;

import java.lang.reflect.Field;
import sun.misc.Unsafe;

/** The calls of GTNHLib's class that the vertex formats make, without the LWJGL natives it loads. */
public final class MemoryUtilities {
    private static final Unsafe UNSAFE = unsafe();

    private static Unsafe unsafe() {
        try {
            final Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    public static long nmemAlloc(long bytes) {
        return UNSAFE.allocateMemory(bytes);
    }

    public static void nmemFree(long address) {
        UNSAFE.freeMemory(address);
    }

    public static void memPutInt(long address, int value) {
        UNSAFE.putInt(address, value);
    }

    public static int memGetInt(long address) {
        return UNSAFE.getInt(address);
    }

    public static void memPutLong(long address, long value) {
        UNSAFE.putLong(address, value);
    }

    public static void memPutFloat(long address, float value) {
        UNSAFE.putFloat(address, value);
    }

    public static void memPutShort(long address, short value) {
        UNSAFE.putShort(address, value);
    }

    public static void memPutByte(long address, byte value) {
        UNSAFE.putByte(address, value);
    }
}
