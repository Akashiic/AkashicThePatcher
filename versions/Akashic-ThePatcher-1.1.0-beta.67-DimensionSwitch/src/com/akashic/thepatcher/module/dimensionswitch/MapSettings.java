package com.akashic.thepatcher.module.dimensionswitch;

import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.client.Minecraft;

/**
 * JourneyMap writes its nine settings files and reads them back at every dimension change, 50 to 90 ms on the client
 * thread. On the same connection and world id they come from the same folder, so what is in memory stays, and only the
 * writing is done, on another thread.
 */
public final class MapSettings {

    static final boolean ENABLED = DimensionSwitch.enabled("mapSettings");

    private static WeakReference<Object> connection = new WeakReference<Object>(null);
    private static Object world;
    private static ExecutorService writer;

    private MapSettings() {}

    /** From JourneymapClient.loadConfigProperties: true when the settings in memory are the right ones. */
    public static boolean keep(final Object journeymap) {
        if (!ENABLED || !DimensionSwitch.onClientThread()) {
            return false;
        }
        try {
            final Object current = Minecraft.func_71410_x().func_147114_u();
            final Object id = journeymap.getClass().getMethod("getCurrentWorldId").invoke(journeymap);
            final boolean same = current != null && connection.get() == current && (id == null ? world == null : id.equals(world));
            connection = new WeakReference<Object>(current);
            world = id;
            if (same) {
                save(journeymap);
            }
            return same;
        } catch (ReflectiveOperationException | RuntimeException error) {
            BundleLog.error("JourneyMap settings are read again.", error);
            return false;
        }
    }

    private static void save(final Object journeymap) {
        if (writer == null) {
            writer = Executors.newSingleThreadExecutor(new ThreadFactory() {
                @Override
                public Thread newThread(Runnable work) {
                    final Thread thread = new Thread(work, "Akashic JourneyMap settings");
                    thread.setDaemon(true);
                    return thread;
                }
            });
        }
        writer.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    journeymap.getClass().getMethod("saveConfigProperties").invoke(journeymap);
                } catch (InvocationTargetException error) {
                    BundleLog.error("JourneyMap settings could not be saved.", error.getCause());
                } catch (ReflectiveOperationException error) {
                    BundleLog.error("JourneyMap settings could not be saved.", error);
                }
            }
        });
    }
}
