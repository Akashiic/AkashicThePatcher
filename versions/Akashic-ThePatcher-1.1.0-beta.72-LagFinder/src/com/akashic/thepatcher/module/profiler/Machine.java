package com.akashic.thepatcher.module.profiler;

import java.lang.management.CompilationMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;

import com.sun.management.GarbageCollectionNotificationInfo;

/** What the game shares the computer with: garbage collection, the Java compiler, the other threads, the processor's speed. */
final class Machine implements NotificationListener {

    static final class Pause {
        final long startMs;
        final long lengthMs;
        final String what;

        Pause(long startMs, long lengthMs, String what) {
            this.startMs = startMs;
            this.lengthMs = lengthMs;
            this.what = what;
        }
    }

    static final class Busy {
        final long id;
        final String name;
        long before;
        long used;
        /** Bytes of objects it made. */
        long madeBefore;
        long made;

        Busy(long id, String name, long before) {
            this.id = id;
            this.name = name;
            this.before = before;
        }
    }

    private static final int SPIN = 60000;
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
    private static final java.lang.management.OperatingSystemMXBean SYSTEM = ManagementFactory.getOperatingSystemMXBean();
    private static final CompilationMXBean COMPILER = ManagementFactory.getCompilationMXBean();

    final List<Pause> pauses = Collections.synchronizedList(new ArrayList<Pause>());
    final Map<Long, Busy> busy = new HashMap<Long, Busy>();
    /** Time of the same small sum, once a second: it grows when the processor slows down. */
    final List<Long> spins = new ArrayList<Long>();
    final List<Double> systemLoad = new ArrayList<Double>();
    long processCpu;
    long compilerMs;
    long clientAllocated;
    private final long client;
    private final long jvmStart = ManagementFactory.getRuntimeMXBean().getStartTime();
    static volatile int sink;

    Machine(long client) {
        this.client = client;
    }

    void start() {
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (collector instanceof NotificationEmitter) ((NotificationEmitter) collector).addNotificationListener(this, null, null);
        }
        processCpu = -processCpu();
        compilerMs = -compilerMs();
        clientAllocated = -allocated(client);
        threads();
    }

    void stop() {
        for (GarbageCollectorMXBean collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (!(collector instanceof NotificationEmitter)) continue;
            try {
                ((NotificationEmitter) collector).removeNotificationListener(this);
            } catch (javax.management.ListenerNotFoundException e) {
                // Already gone.
            }
        }
        threads();
        processCpu += processCpu();
        compilerMs += compilerMs();
        clientAllocated += allocated(client);
    }

    @Override
    public void handleNotification(Notification notification, Object handback) {
        if (!GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType())) return;
        final GarbageCollectionNotificationInfo info =
            GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData());
        // The concurrent cycles run beside the game: only the pauses stop it.
        if (info.getGcName().contains("Concurrent") || info.getGcAction().contains("GC cycle")) return;
        pauses.add(new Pause(jvmStart + info.getGcInfo().getStartTime(), info.getGcInfo().getDuration(),
            info.getGcName() + " (" + info.getGcCause() + ")"));
    }

    /** Adds to each thread what it used since the last call. */
    void threads() {
        final long[] ids = THREADS.getAllThreadIds();
        for (long id : ids) {
            final long cpu = THREADS.getThreadCpuTime(id);
            if (cpu < 0) continue;
            Busy known = busy.get(id);
            if (known == null) {
                final ThreadInfo info = THREADS.getThreadInfo(id);
                if (info == null) continue;
                busy.put(id, known = new Busy(id, info.getThreadName(), cpu));
                known.madeBefore = allocated(id);
                continue;
            }
            known.used += cpu - known.before;
            known.before = cpu;
            final long made = allocated(id);
            if (made < 0) continue;
            known.made += made - known.madeBefore;
            known.madeBefore = made;
        }
    }

    List<Busy> busiest() {
        final List<Busy> list = new ArrayList<Busy>(busy.values());
        Collections.sort(list, new Comparator<Busy>() {
            @Override
            public int compare(Busy a, Busy b) {
                return Long.compare(b.used, a.used);
            }
        });
        return list;
    }

    void speed() {
        long best = Long.MAX_VALUE;
        for (int turn = 0; turn < 4; turn++) {
            final long from = System.nanoTime();
            int x = turn;
            for (int i = 0; i < SPIN; i++) x = x * 1664525 + 1013904223 ^ x >>> 7;
            sink = x;
            best = Math.min(best, System.nanoTime() - from);
        }
        spins.add(best);
        if (SYSTEM instanceof com.sun.management.OperatingSystemMXBean) {
            final double load = ((com.sun.management.OperatingSystemMXBean) SYSTEM).getSystemCpuLoad();
            if (load >= 0) systemLoad.add(load);
        }
    }

    static MemoryUsage heap() {
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
    }

    /** Used and reserved bytes of the compiled code, all its parts together. */
    static long[] code() {
        long used = 0, max = 0;
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (!pool.getName().startsWith("Code")) continue;
            used += pool.getUsage().getUsed();
            max += Math.max(0, pool.getUsage().getMax());
        }
        return new long[] { used, max };
    }

    private static long processCpu() {
        return SYSTEM instanceof com.sun.management.OperatingSystemMXBean
            ? ((com.sun.management.OperatingSystemMXBean) SYSTEM).getProcessCpuTime() : 0;
    }

    private static long compilerMs() {
        return COMPILER != null && COMPILER.isCompilationTimeMonitoringSupported() ? COMPILER.getTotalCompilationTime() : 0;
    }

    private static long allocated(long thread) {
        return THREADS instanceof com.sun.management.ThreadMXBean
            ? ((com.sun.management.ThreadMXBean) THREADS).getThreadAllocatedBytes(thread) : 0;
    }
}
