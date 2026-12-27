package com.akashic.thepatcher.module.profiler;

import com.gtnewhorizons.angelica.rendering.AngelicaRenderQueue;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.EntityLivingBase;

/** A recording with frames of known lengths, written by the real classes. */
public final class Rehearsal {

    public static final class GuiInventory extends GuiScreen {}

    private static final long MS = 1000000L;

    /** 20000 frames of 10 ms: a world opens in frame 100 (300 ms), an inventory in 1700 (120 ms), the camera turns in 1900 to 1909 (40 ms). */
    public static String report() throws Exception {
        final Minecraft game = Minecraft.func_71410_x();
        final Recording rec = new Recording(Thread.currentThread(), 20, false);
        rec.machine.start();
        rec.starts = new long[1 << 15];
        rec.ticks = new byte[1 << 15];
        long now = rec.startNs;
        final int frames = 20000;
        for (int frame = 0; frame <= frames; frame++) {
            rec.starts[frame] = now;
            rec.moments.frame(frame);
            rec.frames = frame + 1;
            // From here on it is the frame itself.
            AngelicaRenderQueue.time = 0;
            long length = 10 * MS;
            if (frame == 100) {
                game.field_71441_e = new WorldClient();
                game.field_71451_h = new EntityLivingBase();
                length = 300 * MS;
                AngelicaRenderQueue.time = 200 * MS;
            } else if (frame == 1700) {
                game.field_71462_r = new GuiInventory();
                length = 120 * MS;
            } else if (frame == 1720) {
                game.field_71462_r = null;
            } else if (frame >= 1900 && frame < 1910) {
                game.field_71451_h.field_70177_z += 12;
                length = 40 * MS;
            }
            now += length;
        }
        rec.machine.stop();
        rec.endNs = now;
        final Report report = new Report(rec);
        final String text = report.write("teste");
        if (rec.moments.marks.size() != 2) throw new AssertionError("marks: " + rec.moments.marks.size());
        if (rec.moments.built[100] != 200000 || rec.moments.built[101] != 0) throw new AssertionError("block building of the wrong frame");
        return text + "\nCHAT " + report.summary;
    }
}
