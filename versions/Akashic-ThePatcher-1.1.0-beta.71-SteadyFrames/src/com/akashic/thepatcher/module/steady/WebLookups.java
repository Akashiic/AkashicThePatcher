package com.akashic.thepatcher.module.steady;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.akashic.thepatcher.util.BundleLog;

/**
 * Mods ask web sites in the middle of the game, and everything stands still until they answer. For their newest version: Wireless Crafting Terminal eight seconds after entering a world, on the thread of the game and on the one of
 * the server, and Salis Arcana when the first player joins, on the one of the server. Neither has a time limit. And
 * CustomNPC+ asks who the owner of a bound item is while it draws the text of the item, for up to ten seconds, and again
 * for each picture when there is no answer. The questions go to a thread of their own here.
 */
public final class WebLookups {

    static final boolean ENABLED = SteadyFrames.enabled("webLookups");
    private static boolean asked;
    private static volatile String answer;

    private static final long AGAIN = 60L * 1000 * 1000 * 1000;
    private static final Map<String, Owner> OWNERS = new ConcurrentHashMap<>();

    private WebLookups() {}

    /** At the start of Wireless Crafting Terminal's check, on each tick until it is done. True to come back later. */
    public static boolean waiting(Object handler) {
        if (!ENABLED || answer != null) return false;
        synchronized (WebLookups.class) {
            if (asked) return true;
            asked = true;
        }
        // An empty answer leaves the check waiting for good; the mod would have stopped the game with an error.
        run(() -> answer = (String) method(handler, "fetchVersion").invoke(handler));
        return true;
    }

    /** At the start of Wireless Crafting Terminal's question: the answer, or null to ask. */
    public static String answer() {
        return answer;
    }

    /** At the start of what Salis Arcana does when a player joins, which is to send that player a message. True if done here. */
    public static boolean joined(Object updater, Object event) {
        if (!ENABLED || Thread.currentThread() instanceof Lookup) return false;
        run(() -> method(updater, "onLogin").invoke(updater, event));
        return true;
    }

    /** At the start of CustomNPC+'s question who the owner is: the name, or null to ask. */
    public static String owner(Object binding, String id) {
        if (!ENABLED || id == null || Thread.currentThread() instanceof Lookup) return null;
        final Owner known = OWNERS.get(id);
        if (known != null && (known.name != null || System.nanoTime() - known.asked < AGAIN)) {
            return known.name != null ? known.name : "...";
        }
        final Owner owner = new Owner(System.nanoTime());
        OWNERS.put(id, owner);
        run(() -> {
            final Object name = method(binding, "getUsernameFromUUID").invoke(binding, id);
            // What the mod says when it could not find out; asked again later.
            if (name != null && !"null".equals(name)) owner.name = (String) name;
        });
        return "...";
    }

    private static final class Owner {
        final long asked;
        volatile String name;

        Owner(long asked) {
            this.asked = asked;
        }
    }

    private interface Task {
        void run() throws ReflectiveOperationException;
    }

    private static final class Lookup extends Thread {
        private final Task task;

        Lookup(Task task) {
            super("Akashic-WebLookup");
            this.task = task;
            setDaemon(true);
        }

        @Override
        public void run() {
            try {
                task.run();
            } catch (InvocationTargetException failed) {
                BundleLog.info("Web lookup failed: " + failed.getCause());
            } catch (ReflectiveOperationException | RuntimeException failed) {
                BundleLog.info("Web lookup failed: " + failed);
            }
        }
    }

    private static void run(Task task) {
        new Lookup(task).start();
    }

    private static Method method(Object owner, String name) throws NoSuchMethodException {
        for (Method method : owner.getClass().getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                method.setAccessible(true);
                return method;
            }
        }
        throw new NoSuchMethodException(name);
    }
}
