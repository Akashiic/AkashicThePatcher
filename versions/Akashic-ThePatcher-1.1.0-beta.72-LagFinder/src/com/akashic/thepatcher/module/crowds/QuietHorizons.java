package com.akashic.thepatcher.module.crowds;

import com.akashic.thepatcher.util.BundleLog;
import com.seibel.distanthorizons.core.render.MiraiRendererQuiescence;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;

/**
 * Distant terrain that nobody sees.
 *
 * With its renderer off, Mirai leaves the terrain of a remote server alone, but in a world of one player each chunk that was loaded,
 * saved or clicked was still turned into distant terrain: one core for the first ten seconds and hundreds of megabytes of memory.
 * Now that asks the same question, MiraiRendererQuiescence.isActive(), which reads the setting that the renderer itself reads before
 * it draws, so with the renderer on again the next chunk is built. Chunks that were visited while it was off have distant terrain
 * once they are loaded, saved or clicked again.
 *
 * A dedicated server builds for its players, and a world that is open to the network for its guests: nothing changes there. In all
 * cases a chunk that is not ready is left out before it is copied, not after it.
 */
public final class QuietHorizons {

    /** Distant Horizons without the changes of Mirai does not have the question. */
    private static volatile boolean unknown;

    private QuietHorizons() {}

    /** The first condition of ForgeServerProxy.serverChunkSaveEvent and clickBlockEvent. */
    public static boolean wanted(boolean server, boolean dedicated) {
        return server && (dedicated || unknown || !quiet());
    }

    /** The first condition of ForgeServerProxy.serverChunkLoadEvent. */
    public static boolean loaded(boolean server, boolean dedicated, ChunkEvent.Load event) {
        if (!wanted(server, dedicated)) return false;
        final Chunk chunk = event.getChunk();
        return chunk.field_76646_k && chunk.field_150814_l;
    }

    private static boolean quiet() {
        try {
            return MiraiRendererQuiescence.isActive() && !Guests.allowed();
        } catch (LinkageError error) {
            unknown = true;
            BundleLog.error("Crowds: distant terrain is built as before.", error);
            return false;
        }
    }

    /** Apart, because a dedicated server does not have IntegratedServer. */
    private static final class Guests {
        static boolean allowed() {
            final MinecraftServer server = MinecraftServer.func_71276_C();
            return !(server instanceof IntegratedServer) || ((IntegratedServer) server).func_71344_c();
        }
    }
}
