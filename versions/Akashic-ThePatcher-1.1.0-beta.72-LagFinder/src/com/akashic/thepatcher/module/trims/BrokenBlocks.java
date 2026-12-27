package com.akashic.thepatcher.module.trims;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;

/**
 * One block that cannot be drawn closed the game, and closed it again each time the player came back: a machine whose data are not there,
 * for example (seen in the lab: BlockBaseMachine of IndustrialUpgrade). Such a block is left out now, the log names it, and it is
 * drawn anew once for each stay in a world, a second later, in case its data were only late.
 *
 * Angelica draws each block by itself and then takes what is in the tessellator, so nothing of the block that failed gets into the picture.
 */
public final class BrokenBlocks {

    private static final int LINES = 40, PLACES = 4096;
    private static final Map<String, Boolean> KINDS = new ConcurrentHashMap<String, Boolean>();
    private static final Map<Long, Boolean> AGAIN = new ConcurrentHashMap<Long, Boolean>();
    /** The world that the places of AGAIN are in. */
    private static WeakReference<Object> seen = new WeakReference<Object>(null);

    private BrokenBlocks() {}

    /** In place of renderBlocks.renderBlockByRenderType(block, x, y, z), on any thread that builds terrain. */
    public static boolean draw(RenderBlocks blocks, Block block, int x, int y, int z, Tessellator tessellator) {
        try {
            return blocks.func_147805_b(block, x, y, z);
        } catch (RuntimeException | LinkageError | StackOverflowError error) {
            clear(blocks, tessellator, error);
            tessellator.func_78373_b(-(x & ~15), -(y & ~15), -(z & ~15));
            told(block, x, y, z, error);
            return false;
        }
    }

    /** The vertices drawn before the fault go, and what a renderer sets and takes back at its end. If not possible the fault takes its old way. */
    private static void clear(RenderBlocks blocks, Tessellator tessellator, Throwable error) {
        try {
            final Method reset = Tessellator.class.getDeclaredMethod("func_78379_d");
            reset.setAccessible(true);
            reset.invoke(tessellator);
            blocks.func_147771_a();
            final RenderBlocks fresh = new RenderBlocks();
            for (Field field : RenderBlocks.class.getDeclaredFields()) {
                if (!field.getName().startsWith("field_") || !field.getType().isPrimitive()) continue;
                if ((field.getModifiers() & (Modifier.STATIC | Modifier.FINAL)) != 0) continue;
                field.setAccessible(true);
                field.set(blocks, field.get(fresh));
            }
        } catch (ReflectiveOperationException | LinkageError impossible) {
            if (error instanceof Error) throw (Error) error;
            throw (RuntimeException) error;
        }
    }

    private static void told(Block block, int x, int y, int z, Throwable error) {
        final String kind = block.getClass().getName() + " " + block.func_149739_a();
        if (KINDS.size() < LINES && KINDS.putIfAbsent(kind, true) == null) {
            BundleLog.error("Broken block left out of the picture: " + kind + " at " + x + " " + y + " " + z
                + ". The game would have closed here. More of this kind are not listed.", error);
        }
        final long place = (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
        forgetOtherWorlds();
        if (AGAIN.size() < PLACES && AGAIN.putIfAbsent(place, true) == null) Later.EXECUTOR.schedule(new Again(x, y, z), 1, TimeUnit.SECONDS);
    }

    private static synchronized void forgetOtherWorlds() {
        final Minecraft game = Minecraft.func_71410_x();
        final Object world = game == null ? null : game.field_71441_e;
        if (world == seen.get()) return;
        seen = new WeakReference<Object>(world);
        AGAIN.clear();
    }

    private static final class Later {
        static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable work) {
                final Thread thread = new Thread(work, "Akashic-BrokenBlocks");
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    /** First on the thread that waits, then on the game's. */
    private static final class Again implements Runnable {
        private final int x, y, z;
        private boolean waited;

        Again(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public void run() {
            final Minecraft game = Minecraft.func_71410_x();
            if (!waited) {
                waited = true;
                game.func_152344_a(this);
            } else if (game.field_71441_e != null) {
                game.field_71441_e.func_147471_g(x, y, z);
            }
        }
    }
}
