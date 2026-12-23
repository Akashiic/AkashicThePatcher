package com.akashic.thepatcher.module.framecost;

import com.akashic.thepatcher.util.BundleLog;

/**
 * Lets the frame go first when the processor is full. On Windows the Java compiler threads run above every thread of the
 * game, and the client thread has the same priority as the dozens of threads that load maps, distant terrain and skins,
 * so on a laptop with four cores each of them can hold a frame. Newer versions of Minecraft raise the same two threads.
 *
 * A thread takes the priority of the one that creates it. The values used here, 9 and 7, are ones no mod asks for, so a
 * thread found with them just inherited them, and goes back to normal. Client only, with more than four processors.
 */
public final class ThreadPriorities implements Runnable {

    public static final String DISABLE = "akashic.threadPriorities.disable";
    private static final int CLIENT = 9;
    private static final int SERVER = 7;
    private static final long EVERY_MS = 5000;

    private ThreadPriorities() {}

    static void start() {
        if (Boolean.getBoolean(DISABLE) || Runtime.getRuntime().availableProcessors() <= 4) return;
        final Thread thread = new Thread(new ThreadPriorities(), "Akashic-ThreadPriorities");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY);
        thread.start();
    }

    @Override
    public void run() {
        boolean told = false;
        try {
            while (true) {
                Thread.sleep(EVERY_MS);
                if (sweep(all()) && !told) {
                    told = true;
                    BundleLog.info("The client thread goes before the background threads.");
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            BundleLog.warn("Thread priorities left as they are: " + e);
        }
    }

    /** @return true if the client thread was raised. Package-private for the gate. */
    static boolean sweep(Thread[] threads) {
        boolean raised = false;
        for (Thread thread : threads) {
            if (thread == null) break;
            final int now = thread.getPriority();
            final int wanted = "Client thread".equals(thread.getName()) ? CLIENT
                : "Server thread".equals(thread.getName()) ? SERVER
                : now == CLIENT || now == SERVER ? Thread.NORM_PRIORITY : now;
            if (now == wanted) continue;
            thread.setPriority(wanted);
            raised |= wanted == CLIENT;
        }
        return raised;
    }

    private static Thread[] all() {
        ThreadGroup group = Thread.currentThread().getThreadGroup();
        while (group.getParent() != null) group = group.getParent();
        Thread[] threads = new Thread[group.activeCount() + 64];
        while (group.enumerate(threads) == threads.length) threads = new Thread[threads.length * 2];
        return threads;
    }
}
