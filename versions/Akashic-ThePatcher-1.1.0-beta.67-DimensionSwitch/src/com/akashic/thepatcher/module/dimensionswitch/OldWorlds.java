package com.akashic.thepatcher.module.dimensionswitch;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.concurrent.TimeUnit;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.client.multiplayer.WorldClient;

/**
 * Frees the chunks of the worlds that the player left. Several mods keep a reference to an old client world: Mirai one
 * for each dimension visited, Matter Overdrive's star map the first one. Each held about 20 MB of blocks until the game
 * closed. The game never goes back to an old client world, so half a minute after leaving it, when map mods have finished
 * with it, its list of chunks is emptied. Whoever still has the world has only its shell.
 */
public final class OldWorlds {

    static final boolean ENABLED = DimensionSwitch.enabled("oldWorlds");
    private static final long WAIT = TimeUnit.SECONDS.toNanos(30);
    private static final ArrayDeque<Left> LEFT = new ArrayDeque<Left>();

    private static boolean failed;

    private OldWorlds() {}

    /** What MixinChunkProviderClientForget adds to the store of a client world's chunks. */
    public interface ChunkStore {
        void akashic$forgetChunks() throws ReflectiveOperationException;
    }

    /** From Minecraft.loadWorld, with the world that is being left. */
    static void left(WorldClient world) {
        if (ENABLED && !failed) {
            LEFT.add(new Left(world));
        }
    }

    /** Once per frame, on the client thread. */
    static void frame(WorldClient current) {
        final Left oldest = LEFT.peek();
        if (oldest == null || System.nanoTime() - oldest.since < WAIT) {
            return;
        }
        LEFT.remove();
        final WorldClient world = oldest.world.get();
        if (world != null && world != current && world.func_72863_F() instanceof ChunkStore) {
            try {
                ((ChunkStore) world.func_72863_F()).akashic$forgetChunks();
            } catch (ReflectiveOperationException | RuntimeException error) {
                failed = true;
                LEFT.clear();
                BundleLog.error("The chunks of old worlds stay in memory.", error);
            }
        }
    }

    private static final class Left {
        final WeakReference<WorldClient> world;
        final long since = System.nanoTime();

        Left(WorldClient world) {
            this.world = new WeakReference<WorldClient>(world);
        }
    }
}
