package com.akashic.thepatcher.module.framecost;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.akashic.thepatcher.util.BundleLog;

import cpw.mods.fml.common.eventhandler.ASMEventHandler;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventBus;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.IEventExceptionHandler;
import cpw.mods.fml.common.eventhandler.IEventListener;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Straight-line delivery of the Forge events that are posted all the time.
 *
 * EventBus.post walks an array and reaches each handler through two calls the JIT can not resolve, because every handler
 * of the pack goes through the same two instructions: hundreds of thousands of cache misses per second in TEOF. Once a
 * listener array proves to be hot, a class is generated with one direct call per handler, in the same order, with the
 * same cancelled and phase rules, and used while that array is the current one. The array is still the source of truth:
 * a registration makes Forge build another array, which goes through the original loop until it is hot too.
 */
public final class EventLanes {

    public static final String DISABLE = "akashic.eventLanes.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);
    /** Set while Opis or the profiler of this mod times every handler, which only the original loop allows. */
    public static volatile boolean paused;

    /** Priorities count as listeners, so this is two or more handlers. */
    private static final int MIN = 3;
    private static final int CHUNK = 24;
    private static final int SAMPLE = 63;
    private static final int HOT = 6;
    private static final int MAX_LANES = 512;

    /** Runs the listeners it was made from. */
    public abstract static class Lane {
        public abstract void run(Event event, EventBus bus, IEventListener[] listeners);
    }

    private static final class Entry {
        final WeakReference<IEventListener[]> key;
        final Lane lane;

        Entry(IEventListener[] key, Lane lane) {
            this.key = new WeakReference<IEventListener[]>(key);
            this.lane = lane;
        }
    }

    /** Open addressing by identity hash, replaced as a whole on each change. */
    private static volatile Entry[] table = new Entry[64];
    private static int misses;
    private static boolean broken;
    private static Thread worker;
    private static final IdentityHashMap<IEventListener[], int[]> counts = new IdentityHashMap<IEventListener[], int[]>();
    private static final ArrayList<IEventListener[]> wanted = new ArrayList<IEventListener[]>();

    private EventLanes() {}

    /**
     * Called first thing by EventBus.post.
     *
     * @return -1 when the original loop has to run, otherwise the result of post (0 or 1)
     */
    public static int post(EventBus bus, int id, Event event) {
        if (!enabled || paused) return -1;
        final IEventListener[] listeners = event.getListenerList().getListeners(id);
        if (listeners.length < MIN) return -1;
        final Entry[] entries = table;
        final int mask = entries.length - 1;
        for (int i = System.identityHashCode(listeners) & mask;; i = i + 1 & mask) {
            final Entry entry = entries[i];
            if (entry == null) break;
            if (entry.key.get() == listeners) {
                if (entry.lane == null) return -1;
                entry.lane.run(event, bus, listeners);
                return event.isCancelable() && event.isCanceled() ? 1 : 0;
            }
        }
        // A race only loses a sample.
        if ((++misses & SAMPLE) == 0) sample(listeners);
        return -1;
    }

    private static void sample(IEventListener[] listeners) {
        synchronized (wanted) {
            if (broken) return;
            int[] count = counts.get(listeners);
            if (count == null) {
                if (counts.size() > 4096) counts.clear();
                counts.put(listeners, count = new int[1]);
            }
            if (++count[0] < HOT) return;
            counts.remove(listeners);
            wanted.add(listeners);
            if (worker == null) {
                worker = new Thread("Akashic-EventLanes") {
                    @Override
                    public void run() {
                        work();
                    }
                };
                worker.setDaemon(true);
                worker.setPriority(Thread.MIN_PRIORITY);
                worker.start();
            }
            wanted.notify();
        }
    }

    private static void work() {
        final Opis opis = Opis.find();
        long purge = System.nanoTime();
        while (true) {
            try {
                IEventListener[] next = null;
                synchronized (wanted) {
                    if (wanted.isEmpty()) wanted.wait(500);
                    if (!wanted.isEmpty()) next = wanted.remove(wanted.size() - 1);
                }
                if (next != null) add(next);
                next = null;
                if (opis != null) paused = opis.timing() || Pause.held();
                if (System.nanoTime() - purge > 20000000000L) {
                    purge = System.nanoTime();
                    synchronized (wanted) {
                        // Samples of arrays that never got hot would keep their handlers alive.
                        counts.clear();
                    }
                    replace(null, null);
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable e) {
                synchronized (wanted) {
                    broken = true;
                    wanted.clear();
                    counts.clear();
                }
                table = new Entry[64];
                BundleLog.warn("Event lanes stopped, events go back to the original loop: " + e);
                return;
            }
        }
    }

    /** Other code of this mod that needs the original loop. */
    public static final class Pause {
        private static volatile boolean hold;

        private Pause() {}

        public static void set(boolean on) {
            hold = on;
            paused = on;
        }

        static boolean held() {
            return hold;
        }
    }

    private static void add(IEventListener[] listeners) throws Exception {
        Lane lane = null;
        try {
            lane = compile(listeners.clone());
        } catch (Exception e) {
            // One odd listener: that event keeps the original loop.
            BundleLog.info("Event lane not made for a list of " + listeners.length + ": " + e);
        } catch (LinkageError e) {
            BundleLog.info("Event lane not made for a list of " + listeners.length + ": " + e);
        }
        replace(listeners, lane);
    }

    /** Drops the lanes whose array Forge has already replaced and adds one. */
    private static void replace(IEventListener[] key, Lane lane) {
        final Entry[] old = table;
        final List<Entry> live = new ArrayList<Entry>();
        final List<IEventListener[]> keys = new ArrayList<IEventListener[]>();
        for (Entry entry : old) {
            final IEventListener[] array = entry == null ? null : entry.key.get();
            if (array == null || array == key) continue;
            live.add(entry);
            keys.add(array);
        }
        if (key != null && live.size() < MAX_LANES) {
            live.add(new Entry(key, lane));
            keys.add(key);
        }
        int size = 64;
        while (size < live.size() * 4) size <<= 1;
        final Entry[] fresh = new Entry[size];
        for (int k = 0; k < live.size(); k++) {
            int i = System.identityHashCode(keys.get(k)) & size - 1;
            while (fresh[i] != null) i = i + 1 & size - 1;
            fresh[i] = live.get(k);
        }
        table = fresh;
    }

    /** What EventBus.post does with an exception. */
    public static RuntimeException failed(EventBus bus, Event event, IEventListener[] listeners, int index, Throwable error) {
        try {
            final Field field = EventBus.class.getDeclaredField("exceptionHandler");
            field.setAccessible(true);
            ((IEventExceptionHandler) field.get(bus)).handleException(bus, event, listeners, index, error);
        } catch (NoSuchFieldException e) {
            BundleLog.error("Exception in an event handler: " + listeners[index], error);
        } catch (IllegalAccessException e) {
            BundleLog.error("Exception in an event handler: " + listeners[index], error);
        }
        if (error instanceof RuntimeException) throw (RuntimeException) error;
        if (error instanceof Error) throw (Error) error;
        throw new RuntimeException(error);
    }

    private static final class Loader extends ClassLoader {
        Loader(ClassLoader parent) {
            super(parent);
        }

        Class<?> define(String name, byte[] bytes) {
            return defineClass(name, bytes, 0, bytes.length);
        }
    }

    private static final String LANE = Type.getInternalName(Lane.class);
    private static final String EVENT = Type.getInternalName(Event.class);
    private static final String LISTENER = Type.getInternalName(IEventListener.class);
    private static final String PRIORITY = Type.getInternalName(EventPriority.class);
    private static final String SELF = Type.getInternalName(EventLanes.class);
    private static final String RUN = "(" + Type.getDescriptor(Event.class) + Type.getDescriptor(EventBus.class)
        + Type.getDescriptor(IEventListener[].class) + ")V";
    private static int serial;

    /** One handler as the generated class will call it. */
    private static final class Call {
        Object target;
        String type;
        Method method;
        boolean receiveCanceled = true;
    }

    /** Package-private for the gate. */
    static Lane compile(IEventListener[] listeners) throws Exception {
        final Map<Class<?>, Method> callbacks = callbacks();
        final Field handler = ASMEventHandler.class.getDeclaredField("handler");
        final Field info = ASMEventHandler.class.getDeclaredField("subInfo");
        handler.setAccessible(true);
        info.setAccessible(true);
        final ClassLoader game = EventBus.class.getClassLoader();
        final Call[] calls = new Call[listeners.length];
        final Object[] targets = new Object[listeners.length];
        for (int i = 0; i < listeners.length; i++) {
            final Call call = calls[i] = new Call();
            call.target = listeners[i];
            call.type = listeners[i] instanceof EventPriority ? PRIORITY : LISTENER;
            if (listeners[i].getClass() == ASMEventHandler.class) {
                final Object wrapper = handler.get(listeners[i]);
                if (wrapper == null) throw new IllegalStateException("handler without target");
                call.target = wrapper;
                call.receiveCanceled = ((SubscribeEvent) info.get(listeners[i])).receiveCanceled();
                final Method method = callbacks.get(wrapper.getClass());
                if (method != null) direct(call, wrapper, method, game);
            }
            targets[i] = call.target;
        }

        final String name = "com/akashic/thepatcher/module/framecost/Lane_" + serial++;
        final ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        // Version 50 without frames: the type-inferring verifier, as Forge does for its own handlers.
        out.visit(Opcodes.V1_5, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SUPER, name, null, LANE, null);
        MethodVisitor code = out.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        code.visitCode();
        code.visitVarInsn(Opcodes.ALOAD, 0);
        code.visitMethodInsn(Opcodes.INVOKESPECIAL, LANE, "<init>", "()V", false);
        code.visitInsn(Opcodes.RETURN);
        code.visitMaxs(0, 0);
        code.visitEnd();

        // Static finals: the JIT takes them as constants, so every call below has a known receiver.
        code = out.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        code.visitCode();
        code.visitMethodInsn(Opcodes.INVOKESTATIC, SELF, "takeTargets", "()[Ljava/lang/Object;", false);
        code.visitVarInsn(Opcodes.ASTORE, 0);
        for (int i = 0; i < calls.length; i++) {
            final String desc = "L" + calls[i].type + ";";
            out.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL, "h" + i, desc, null, null).visitEnd();
            code.visitVarInsn(Opcodes.ALOAD, 0);
            push(code, i);
            code.visitInsn(Opcodes.AALOAD);
            code.visitTypeInsn(Opcodes.CHECKCAST, calls[i].type);
            code.visitFieldInsn(Opcodes.PUTSTATIC, name, "h" + i, desc);
        }
        code.visitInsn(Opcodes.RETURN);
        code.visitMaxs(0, 0);
        code.visitEnd();

        code = out.visitMethod(Opcodes.ACC_PUBLIC, "run", RUN, null, null);
        code.visitCode();
        for (int from = 0; from < calls.length; from += CHUNK) {
            for (int v = 1; v <= 3; v++) code.visitVarInsn(Opcodes.ALOAD, v);
            code.visitMethodInsn(Opcodes.INVOKESTATIC, name, "run" + from, RUN, false);
        }
        code.visitInsn(Opcodes.RETURN);
        code.visitMaxs(0, 0);
        code.visitEnd();
        for (int from = 0; from < calls.length; from += CHUNK) {
            chunk(out, name, calls, from, Math.min(calls.length, from + CHUNK));
        }
        out.visitEnd();

        final Class<?> made = new Loader(game).define(name.replace('/', '.'), out.toByteArray());
        synchronized (Lane.class) {
            pending = targets;
            try {
                return (Lane) made.getConstructor().newInstance();
            } finally {
                pending = null;
            }
        }
    }

    private static Object[] pending;

    /** For the static initializer of a generated class only. */
    public static Object[] takeTargets() {
        return pending;
    }

    /** Skips Forge's generated wrapper when the handler method can be called by name from another class. */
    private static void direct(Call call, Object wrapper, Method method, ClassLoader game) throws Exception {
        final Class<?> owner = method.getDeclaringClass();
        if (owner.isInterface() || Modifier.isStatic(method.getModifiers()) || !reachable(owner, game)
            || !Modifier.isPublic(method.getModifiers()) || !reachable(method.getParameterTypes()[0], game)) return;
        final Object target = wrapper.getClass().getField("instance").get(wrapper);
        if (!owner.isInstance(target)) return;
        call.target = target;
        call.type = Type.getInternalName(owner);
        call.method = method;
    }

    private static boolean reachable(Class<?> type, ClassLoader game) {
        for (Class<?> c = type; c != null; c = c.getDeclaringClass()) {
            if (!Modifier.isPublic(c.getModifiers())) return false;
        }
        try {
            return Class.forName(type.getName(), false, game) == type;
        } catch (ClassNotFoundException e) {
            return false;
        } catch (LinkageError e) {
            return false;
        }
    }

    private static void chunk(ClassWriter out, String name, Call[] calls, int from, int to) {
        final MethodVisitor code = out.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC, "run" + from, RUN, null, null);
        final Label start = new Label();
        final Label end = new Label();
        final Label caught = new Label();
        code.visitCode();
        push(code, from);
        code.visitVarInsn(Opcodes.ISTORE, 3);
        code.visitTryCatchBlock(start, end, caught, "java/lang/Throwable");
        code.visitLabel(start);
        code.visitVarInsn(Opcodes.ALOAD, 0);
        code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, EVENT, "isCancelable", "()Z", false);
        code.visitVarInsn(Opcodes.ISTORE, 4);
        for (int i = from; i < to; i++) {
            final Call call = calls[i];
            final Label skip = new Label();
            if (i > from) {
                push(code, i);
                code.visitVarInsn(Opcodes.ISTORE, 3);
            }
            if (!call.receiveCanceled) {
                final Label go = new Label();
                code.visitVarInsn(Opcodes.ILOAD, 4);
                code.visitJumpInsn(Opcodes.IFEQ, go);
                code.visitVarInsn(Opcodes.ALOAD, 0);
                code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, EVENT, "isCanceled", "()Z", false);
                code.visitJumpInsn(Opcodes.IFNE, skip);
                code.visitLabel(go);
            }
            code.visitFieldInsn(Opcodes.GETSTATIC, name, "h" + i, "L" + call.type + ";");
            code.visitVarInsn(Opcodes.ALOAD, 0);
            if (call.method != null) {
                code.visitTypeInsn(Opcodes.CHECKCAST, Type.getInternalName(call.method.getParameterTypes()[0]));
                final Type result = Type.getReturnType(call.method);
                code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, call.type, call.method.getName(),
                    Type.getMethodDescriptor(call.method), false);
                if (result.getSize() > 0) code.visitInsn(result.getSize() == 2 ? Opcodes.POP2 : Opcodes.POP);
            } else {
                final boolean priority = call.type.equals(PRIORITY);
                code.visitMethodInsn(priority ? Opcodes.INVOKEVIRTUAL : Opcodes.INVOKEINTERFACE, call.type, "invoke",
                    "(" + Type.getDescriptor(Event.class) + ")V", !priority);
            }
            code.visitLabel(skip);
        }
        code.visitLabel(end);
        code.visitInsn(Opcodes.RETURN);
        code.visitLabel(caught);
        code.visitVarInsn(Opcodes.ASTORE, 4);
        code.visitVarInsn(Opcodes.ALOAD, 1);
        code.visitVarInsn(Opcodes.ALOAD, 0);
        code.visitVarInsn(Opcodes.ALOAD, 2);
        code.visitVarInsn(Opcodes.ILOAD, 3);
        code.visitVarInsn(Opcodes.ALOAD, 4);
        code.visitMethodInsn(Opcodes.INVOKESTATIC, SELF, "failed", "(" + Type.getDescriptor(EventBus.class)
            + Type.getDescriptor(Event.class) + Type.getDescriptor(IEventListener[].class)
            + "ILjava/lang/Throwable;)Ljava/lang/RuntimeException;", false);
        code.visitInsn(Opcodes.ATHROW);
        code.visitMaxs(0, 0);
        code.visitEnd();
    }

    private static void push(MethodVisitor code, int value) {
        if (value <= 5) code.visitInsn(Opcodes.ICONST_0 + value);
        else code.visitIntInsn(value <= Byte.MAX_VALUE ? Opcodes.BIPUSH : Opcodes.SIPUSH, value);
    }

    /** Forge's own cache of wrappers, the other way round. */
    private static Map<Class<?>, Method> callbacks() throws Exception {
        final Map<Class<?>, Method> result = new IdentityHashMap<Class<?>, Method>();
        final Field field = ASMEventHandler.class.getDeclaredField("cache");
        field.setAccessible(true);
        final Map<?, ?> cache = (Map<?, ?>) field.get(null);
        for (int attempt = 0;; attempt++) {
            try {
                result.clear();
                for (Map.Entry<?, ?> entry : cache.entrySet()) {
                    result.put((Class<?>) entry.getValue(), (Method) entry.getKey());
                }
                return result;
            } catch (java.util.ConcurrentModificationException e) {
                // A mod is registering handlers right now. Without the methods, the wrappers are called instead.
                if (attempt == 3) return new IdentityHashMap<Class<?>, Method>();
                Thread.sleep(20);
            }
        }
    }

    /** Opis replaces the profiler of its event section while a player looks at its event table. */
    private static final class Opis {
        private Object section;
        private Field profiler;

        static Opis find() {
            try {
                final Class<?> type = Class.forName("mcp.mobius.mobiuscore.profiler.ProfilerSection", true,
                    EventBus.class.getClassLoader());
                final Opis opis = new Opis();
                opis.section = type.getField("EVENT_INVOKE").get(null);
                opis.profiler = type.getDeclaredField("profiler");
                opis.profiler.setAccessible(true);
                return opis;
            } catch (Exception e) {
                return null;
            } catch (LinkageError e) {
                return null;
            }
        }

        boolean timing() throws IllegalAccessException {
            final Object current = profiler.get(section);
            return current != null && !current.getClass().getSimpleName().equals("DummyProfiler");
        }
    }
}
