package com.akashic.thepatcher.module.steady;

/**
 * How many of the late ticks one frame runs. The game runs all of them, up to 10, before it draws again: after a frame
 * that took half a second come 10 ticks in one go, and when those take half a second too, the next frame gets 10 more,
 * for as long as the ticks are that expensive. The picture then changes twice a second, although a tick and a frame
 * together would take less than 100 ms.
 *
 * Here a frame runs late ticks only while they fit in a few milliseconds, always at least one, and the rest waits for
 * the next frames. Where drawing is what takes long, ticks get as much time as the drawing, so that the game does not
 * slow down for a picture that would be slow anyway. No tick is lost that the game would run while frames keep up with
 * it, and like the game this forgets what is more than 10 late.
 */
public final class TickPacing {

    /** Not final so that it can be compared inside one game. */
    static boolean enabled = SteadyFrames.enabled("tickPacing");

    /** As many as the game itself keeps. */
    private static final int MOST = 10;
    /** Late ticks run while they fit in this, whatever left them behind. */
    private static final long CATCH_UP = 20000000L;
    /** The ticks that became due during the last frame may take this long, or as long as a frame takes to draw. */
    private static final long IN_TIME = 60000000L;
    /** With more than this many due at once the last frame was a freeze, unless drawing always takes that long. */
    private static final int FREEZE = 4;
    private static final long SLOW_DRAWING = 100000000L;

    private static int late;
    private static int due;
    private static int done = -1;
    private static long started;
    private static long lastCheck;
    private static long cost;
    /** Time between the last tick of a frame and the first of the next; one freeze hardly moves it. */
    private static long drawing;

    private TickPacing() {}

    /** The clock has counted the ticks since the last frame, and none has run yet. */
    public static void frame() {
        done = -1;
    }

    /**
     * Before each tick, in place of the number of ticks that the loop compares its counter with.
     *
     * @param elapsed the ticks that became due, as the game counted them
     * @param playing false while there is no world or the game is paused: then nothing waits
     */
    public static int limit(int elapsed, boolean playing) {
        return enabled && playing ? limit(elapsed, System.nanoTime()) : off(elapsed);
    }

    private static int off(int elapsed) {
        late = 0;
        lastCheck = 0L;
        return elapsed;
    }

    static int limit(int elapsed, long now) {
        if (done < 0) {
            if (lastCheck != 0L) drawing += (Math.min(now - lastCheck, 2L * drawing + 1000000L) - drawing) / 4;
            done = 0;
            due = elapsed;
            late = Math.min(MOST, late + elapsed);
            started = now;
        } else {
            done++;
            late--;
            // The most recent ones count more, and one that was much slower counts at once.
            final long last = now - lastCheck;
            cost = last > cost ? last : cost + (last - cost) / 4;
        }
        lastCheck = now;
        return done + (another(now - started) ? 1 : 0);
    }

    private static boolean another(long spent) {
        if (late <= 0) return false;
        if (done == 0) return true;
        final long after = spent + cost;
        if (after <= CATCH_UP) return true;
        return done < due && (due <= FREEZE || drawing >= SLOW_DRAWING) && after <= Math.max(IN_TIME, drawing);
    }
}
