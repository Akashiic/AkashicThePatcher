package com.akashic.thepatcher.module.dimensionswitch;

import java.util.Queue;

import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.network.play.server.S26PacketMapChunkBulk;

/**
 * Spreads the chunks that arrive together over several frames. After a freeze (a new world is one) every packet that
 * piled up was applied in one go, a second freeze right after the first. Now each frame applies chunks for up to 20 ms,
 * at least one packet, and leaves the rest, in order, for the next one. The server sends one packet of chunks per tick,
 * so in normal play nothing waits.
 */
public final class ChunkPacing {

    static final boolean ENABLED = DimensionSwitch.enabled("chunkPacing");
    private static final long BUDGET = 20000000L;
    /** With more than this many packets waiting, catching up comes first. */
    private static final int BACKLOG = 400;

    private static int frame = -1;
    private static long spent;
    private static long started;

    private ChunkPacing() {}

    /** Before each packet of the client's queue. True to leave the rest for the next frame. */
    public static boolean shouldWait(Queue<?> waiting) {
        if (!ENABLED || !DimensionSwitch.onClientThread()) {
            return false;
        }
        final long now = System.nanoTime();
        if (started != 0L) {
            spent += now - started;
            started = 0L;
        }
        if (frame != DimensionSwitch.currentFrame()) {
            frame = DimensionSwitch.currentFrame();
            spent = 0L;
        }
        final Object next = waiting.peek();
        if (!(next instanceof S26PacketMapChunkBulk || next instanceof S21PacketChunkData)) {
            return false;
        }
        if (spent > BUDGET && waiting.size() < BACKLOG) {
            return true;
        }
        started = now;
        return false;
    }
}
