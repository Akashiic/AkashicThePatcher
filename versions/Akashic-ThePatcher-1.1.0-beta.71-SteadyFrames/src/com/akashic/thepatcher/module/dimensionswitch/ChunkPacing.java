package com.akashic.thepatcher.module.dimensionswitch;

import java.util.Queue;

import com.akashic.thepatcher.module.steady.FrameBudget;
import com.akashic.thepatcher.module.steady.SteadyFrames;

import net.minecraft.client.Minecraft;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.network.play.server.S26PacketMapChunkBulk;

/**
 * Spreads the packets that arrive together over several frames. After a freeze (a new world is one) every packet that
 * piled up was applied in one go, a second freeze right after the first. Now each frame applies chunks for up to 20 ms
 * and everything else for up to 30, at least one packet, and leaves the rest, in order, for the next one. In normal
 * play a tick's packets take less than that and nothing waits.
 */
public final class ChunkPacing {

    static final boolean ENABLED = DimensionSwitch.enabled("chunkPacing");
    /** Without it only the chunks wait, as before beta.71. */
    static boolean all = SteadyFrames.enabled("packetPacing");
    private static final long CHUNKS = 20000000L;
    private static final long OTHERS = 30000000L;

    private static final FrameBudget PACKETS = new FrameBudget();

    private ChunkPacing() {}

    /** Before each packet of the client's queue. True to leave the rest for the next frame. */
    public static boolean shouldWait(Queue<?> waiting) {
        if (!ENABLED || !DimensionSwitch.onClientThread()) {
            return false;
        }
        final Object next = waiting.peek();
        final boolean chunks = next instanceof S26PacketMapChunkBulk || next instanceof S21PacketChunkData;
        // Joining a server and leaving a world wait for packets with no world and no frames in between.
        if (!chunks && (!all || Minecraft.func_71410_x().field_71441_e == null)) {
            return false;
        }
        return PACKETS.wait(DimensionSwitch.currentFrame(), System.nanoTime(), chunks ? CHUNKS : OTHERS);
    }

    /** The client's queue is empty. */
    public static void finished() {
        if (ENABLED && DimensionSwitch.onClientThread()) {
            PACKETS.empty(System.nanoTime());
        }
    }
}
