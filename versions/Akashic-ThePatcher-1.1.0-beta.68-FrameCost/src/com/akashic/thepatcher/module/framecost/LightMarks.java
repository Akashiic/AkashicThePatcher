package com.akashic.thepatcher.module.framecost;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.List;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.World;

/**
 * ArchaicFix tells the world about each block whose light changed, and the renderer then schedules its section, and the
 * ones beside it, to be built again: thousands of times for the same few sections while the terrain of a new dimension
 * arrives. A section is only built after all the light of that call is in place, so asking once for each is enough.
 * Everything else that listens to the world still hears of every block.
 */
public final class LightMarks {

    public static final String DISABLE = "akashic.lightMarks.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final int SIZE = 1024;
    private static final MethodHandle LISTENERS = listeners();

    /** Client thread only: sections already asked for in this call, and the call each one is from. */
    private static final long[] SECTIONS = new long[SIZE];
    private static final int[] CALLS = new int[SIZE];
    private static int call;
    private static int held;
    private static Thread client;

    private LightMarks() {}

    private static MethodHandle listeners() {
        try {
            final Field field = World.class.getDeclaredField("field_73021_x");
            field.setAccessible(true);
            return MethodHandles.lookup().unreflectGetter(field).asType(MethodType.methodType(List.class, World.class));
        } catch (ReflectiveOperationException | RuntimeException e) {
            BundleLog.warn("Light changes left one by one: " + e);
            return null;
        }
    }

    /** First thing in LightingEngine.processLightUpdatesForTypeInner. */
    public static void begin() {
        final Thread now = Thread.currentThread();
        if (client == null && "Client thread".equals(now.getName())) client = now;
        if (now != client) return;
        call++;
        held = 0;
    }

    /** World.func_147479_m, for a block whose light changed. */
    public static void mark(World world, int x, int y, int z) throws Throwable {
        if (!enabled || LISTENERS == null || !world.field_72995_K || Thread.currentThread() != client) {
            world.func_147479_m(x, y, z);
            return;
        }
        final List<?> listeners = (List<?>) LISTENERS.invokeExact(world);
        final boolean known = known(x, y, z);
        for (int i = 0; i < listeners.size(); i++) {
            final IWorldAccess listener = (IWorldAccess) listeners.get(i);
            if (!known || listener.getClass() != RenderGlobal.class) listener.func_147588_b(x, y, z);
        }
    }

    /** Whether every section that the block touches was asked for; they are from now on. */
    private static boolean known(int x, int y, int z) {
        boolean known = true;
        for (int sx = x - 1 >> 4; sx <= x + 1 >> 4; sx++) {
            for (int sz = z - 1 >> 4; sz <= z + 1 >> 4; sz++) {
                for (int sy = y - 1 >> 4; sy <= y + 1 >> 4; sy++) known &= !add(sx, sy, sz);
            }
        }
        return known;
    }

    /** @return true if the section was not there yet, or did not fit */
    private static boolean add(int x, int y, int z) {
        final long section = (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
        int slot = (int) (section * 0x9E3779B97F4A7C15L >>> 54);
        while (CALLS[slot] == call) {
            if (SECTIONS[slot] == section) return false;
            slot = slot + 1 & SIZE - 1;
        }
        if (held >= SIZE / 2) return true;
        held++;
        SECTIONS[slot] = section;
        CALLS[slot] = call;
        return true;
    }
}
