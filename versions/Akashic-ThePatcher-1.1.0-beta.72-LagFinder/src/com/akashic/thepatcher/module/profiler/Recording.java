package com.akashic.thepatcher.module.profiler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * One recording. The client thread only writes the time of each frame; a thread apart looks at what it is doing every
 * few milliseconds, and once a second at the rest of the computer. Nothing of this exists while no recording is on.
 */
public final class Recording implements Runnable {

    static final int EVERY_MS = 5;
    /** While watching, a frame is looked at only after it took longer than this. */
    static final long WATCHED_NS = 34000000L;
    private static final int THREADS_EVERY = 10;
    private static final int KEPT = 4;
    private static final int MAX_FRAMES = 1 << 20;

    final Thread client;
    final boolean watch;
    final long seconds;
    final Machine machine;
    final GpuDelay gpu = new GpuDelay();
    final Moments moments = new Moments();
    final StackTree tree = new StackTree();
    final StackTree others = new StackTree();
    /** Start of each frame, in nanoTime; frame i ends where i + 1 starts. */
    long[] starts = new long[1 << 14];
    byte[] ticks = new byte[1 << 14];
    volatile int frames;
    final long startMs = System.currentTimeMillis();
    final long startNs = System.nanoTime();
    long endNs;
    /** For each sample, the innermost call and the frame. */
    final List<StackTree.Node> samples = new ArrayList<StackTree.Node>();
    int[] sampleFrames = new int[1 << 14];
    private int tick;
    private volatile boolean stop;
    volatile boolean finished;
    /** Where the player was, kept by the client thread. */
    String place = "";

    Recording(Thread client, long seconds, boolean watch) {
        this.client = client;
        this.seconds = seconds;
        this.watch = watch;
        machine = new Machine(client.getId());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) tick++;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRenderStart(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || Thread.currentThread() != client || stop) return;
        final int frame = frames;
        if (frame == starts.length) {
            if (frame == MAX_FRAMES) {
                stop = true;
                return;
            }
            starts = Arrays.copyOf(starts, frame * 2);
            ticks = Arrays.copyOf(ticks, frame * 2);
        }
        starts[frame] = System.nanoTime();
        // The ticks run after the start of the frame before this one.
        if (frame > 0) ticks[frame - 1] = (byte) Math.min(tick, 100);
        tick = 0;
        moments.frame(frame);
        frames = frame + 1;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderEnd(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END && Thread.currentThread() == client && !stop) gpu.frame();
    }

    void finish() {
        stop = true;
    }

    @Override
    public void run() {
        machine.start();
        long second = System.nanoTime();
        int turn = 0;
        try {
            while (!stop) {
                Thread.sleep(EVERY_MS);
                final long now = System.nanoTime();
                if (seconds > 0 && now - startNs > seconds * 1000000000L) stop = true;
                final int frame = frames;
                if (frame > 0 && (!watch || now - starts[frame - 1] > WATCHED_NS)) sample(frame - 1);
                if (++turn % THREADS_EVERY == 0 && !watch) others();
                if (now - second > 1000000000L) {
                    second = now;
                    machine.threads();
                    machine.speed();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            stop = true;
            endNs = System.nanoTime();
            machine.stop();
            finished = true;
        }
    }

    private void sample(int frame) {
        final StackTraceElement[] stack = client.getStackTrace();
        // The frame may have ended while the stack was read: then it says nothing about this one.
        if (stack.length == 0 || frames - 1 != frame) return;
        final int index = samples.size();
        if (index == sampleFrames.length) sampleFrames = Arrays.copyOf(sampleFrames, index * 2);
        sampleFrames[index] = frame;
        samples.add(tree.add(stack));
    }

    /** The threads that used the processor the most until now. */
    private void others() {
        int kept = 0;
        for (Machine.Busy busy : machine.busiest()) {
            if (busy.used == 0 || kept == KEPT) return;
            if (busy.id == client.getId() || busy.id == Thread.currentThread().getId()) continue;
            kept++;
            final Thread thread = find(busy.id);
            if (thread == null || thread.getState() != Thread.State.RUNNABLE) continue;
            final StackTraceElement[] stack = thread.getStackTrace();
            if (stack.length == 0 || isWaiting(stack[0].getMethodName())) continue;
            final StackTraceElement[] named = Arrays.copyOf(stack, stack.length + 1);
            named[stack.length] = new StackTraceElement("[" + busy.name.replace('.', ' ').replace(';', ' ') + "]", "", null, -1);
            others.add(named);
        }
    }

    /** Native calls that wait for the network or a file while Java says that the thread runs. */
    private static boolean isWaiting(String method) {
        return "wait".equals(method) || "epollWait".equals(method) || "poll0".equals(method) || "poll".equals(method)
            || "accept0".equals(method) || "socketRead0".equals(method) || "GetQueuedCompletionStatus".equals(method);
    }

    private Thread[] all = new Thread[0];

    private Thread find(long id) {
        for (int round = 0; round < 2; round++) {
            for (Thread thread : all) if (thread != null && thread.getId() == id) return thread.isAlive() ? thread : null;
            ThreadGroup group = Thread.currentThread().getThreadGroup();
            while (group.getParent() != null) group = group.getParent();
            all = new Thread[group.activeCount() + 64];
            group.enumerate(all);
        }
        return null;
    }
}
