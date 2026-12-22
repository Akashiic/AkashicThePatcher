import com.akashic.thepatcher.module.worldentry.Background;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/** The parts of the world entry fixes that run without the game. */
public final class EntryGate {
    public static void main(String[] args) throws Exception {
        ConcurrentHashMap<List<?>, Object> table = new ConcurrentHashMap<List<?>, Object>();
        for (int i = 0; i < 20000; i++) {
            table.put(Arrays.asList("item" + i, i), i);
        }
        for (int i = 0; i < 50; i++) {
            table.put(Arrays.asList("ranged" + i, new int[] {i, i + 1}), i);
        }
        check("ranged keys, in the table's order", same(expected(table), Background.rangedKeys(table)));
        table.put(Arrays.asList("late", new int[] {7}), 7);
        check("a new key is seen at once", same(expected(table), Background.rangedKeys(table)));

        List<?> gone = expected(table).get(0);
        table.remove(gone);
        table.put(Arrays.asList("swapped", new int[] {8}), 8);
        Thread.sleep(300);
        check("a swapped key is seen after 250 ms", same(expected(table), Background.rangedKeys(table)));
        check("another table is not mixed up", Background.rangedKeys(new ConcurrentHashMap<List<?>, Object>()).isEmpty());

        final Set<Integer> seen = Collections.newSetFromMap(new ConcurrentHashMap<Integer, Boolean>());
        final Set<Integer> priorities = Collections.newSetFromMap(new ConcurrentHashMap<Integer, Boolean>());
        Background.forEach(IntStream.range(0, 5000).boxed().parallel(), i -> {
            seen.add(i);
            priorities.add(Thread.currentThread().getPriority());
        });
        check("every item is visited before forEach returns", seen.size() == 5000);
        check("only at the lowest priority", priorities.equals(Collections.singleton(Thread.MIN_PRIORITY)));
        System.out.println("BETA62_ENTRY_GATE PASS java=" + System.getProperty("java.version"));
    }

    private static List<List<?>> expected(ConcurrentHashMap<List<?>, ?> table) {
        List<List<?>> keys = new ArrayList<List<?>>();
        for (List<?> key : table.keySet()) {
            if (key.get(1) instanceof int[]) {
                keys.add(key);
            }
        }
        return keys;
    }

    private static boolean same(List<List<?>> a, List<List<?>> b) {
        Iterator<List<?>> other = b.iterator();
        for (List<?> key : a) {
            if (!other.hasNext() || other.next() != key) {
                return false;
            }
        }
        return !other.hasNext();
    }

    private static void check(String what, boolean ok) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }
}
