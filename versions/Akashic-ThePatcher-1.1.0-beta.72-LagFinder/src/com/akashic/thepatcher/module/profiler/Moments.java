package com.akashic.thepatcher.module.profiler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.gtnewhorizons.angelica.rendering.AngelicaRenderQueue;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;

/**
 * What the player did and what the game had to build because of it, frame by frame: how far the camera turned, how long the
 * client thread spent on blocks whose drawing code cannot run on other threads, and when a screen or a world opened.
 * Only the client thread writes.
 */
final class Moments {

    static final class Mark {
        final int frame;
        final String what;
        final boolean world;

        Mark(int frame, String what, boolean world) {
            this.frame = frame;
            this.what = what;
            this.world = world;
        }
    }

    private static final int MOST_MARKS = 2000;

    /** Degrees the camera turned during the frame. */
    float[] turned = new float[1 << 14];
    /** Microseconds of block building on the client thread during the frame. */
    int[] built = new int[1 << 14];
    /** Tasks of that kind still waiting when the frame ended, at most. */
    int waiting;
    /** Microseconds of the longest one. */
    int longest;
    /** Whether the renderer that has this queue is there. */
    boolean queue = true;
    final List<Mark> marks = new ArrayList<Mark>();
    private float yaw;
    private float pitch;
    private Object screen;
    private Object world;
    private boolean begun;

    /** At the start of a frame: "frame" is the one that starts, what is read now belongs to the one before it. */
    void frame(int frame) {
        final Minecraft game = Minecraft.func_71410_x();
        final Entity eyes = game.field_71451_h;
        if (frame > 0) {
            if (frame > turned.length) {
                turned = Arrays.copyOf(turned, turned.length * 2);
                built = Arrays.copyOf(built, built.length * 2);
            }
            if (eyes != null) turned[frame - 1] = Math.max(Math.abs(eyes.field_70177_z - yaw), Math.abs(eyes.field_70125_A - pitch));
            if (queue) queue(frame - 1);
        }
        if (eyes != null) {
            yaw = eyes.field_70177_z;
            pitch = eyes.field_70125_A;
        }
        final Object nowScreen = game.field_71462_r;
        final Object nowWorld = game.field_71441_e;
        if (begun) {
            // Seen at the start of the frame after the one where the change was made: its cost is in that one.
            final int at = Math.max(0, frame - 1);
            if (nowWorld != world && nowWorld != null) mark(at, "entrada no mundo (dimensão " + game.field_71441_e.field_73011_w.field_76574_g + ")", true);
            if (nowScreen != screen && nowScreen != null) mark(at, "abrir " + nowScreen.getClass().getSimpleName(), false);
        } else if (nowWorld != null && eyes != null && eyes.field_70173_aa < 100) {
            mark(0, "entrada no mundo (dimensão " + game.field_71441_e.field_73011_w.field_76574_g + ")", true);
        }
        begun = true;
        screen = nowScreen;
        world = nowWorld;
    }

    private void queue(int frame) {
        try {
            built[frame] = (int) Math.min(Integer.MAX_VALUE, AngelicaRenderQueue.getLastFrameTimeNs() / 1000);
            longest = Math.max(longest, (int) Math.min(Integer.MAX_VALUE, AngelicaRenderQueue.getLastFrameLongestTaskNs() / 1000));
            if ((frame & 15) == 0) waiting = Math.max(waiting, AngelicaRenderQueue.getQueueDepth());
        } catch (LinkageError e) {
            queue = false;
        }
    }

    private void mark(int frame, String what, boolean isWorld) {
        if (marks.size() < MOST_MARKS) marks.add(new Mark(frame, what, isWorld));
    }
}
