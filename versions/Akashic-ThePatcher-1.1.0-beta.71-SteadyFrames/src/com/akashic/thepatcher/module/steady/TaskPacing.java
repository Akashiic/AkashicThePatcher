package com.akashic.thepatcher.module.steady;

/**
 * Tasks that other threads hand to the game's thread (Hodgepodge sends the tile entity updates of a chunk that way).
 * The game runs all of them at the start of a tick, with the queue locked. Here a frame spends about 15 ms on them.
 */
public final class TaskPacing {

    /** Not final so that it can be compared inside one game. */
    static boolean enabled = SteadyFrames.enabled("taskPacing");
    private static final long BUDGET = 15000000L;

    private static final FrameBudget TASKS = new FrameBudget();

    private TaskPacing() {}

    /** In place of the question whether the queue is empty, before each task. */
    public static boolean stop(boolean empty, boolean playing) {
        if (empty) {
            if (enabled) TASKS.empty(System.nanoTime());
            return true;
        }
        return enabled && playing && TASKS.wait(SteadyFrames.currentFrame(), System.nanoTime(), BUDGET);
    }
}
