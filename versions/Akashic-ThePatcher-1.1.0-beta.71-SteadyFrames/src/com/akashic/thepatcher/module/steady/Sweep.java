package com.akashic.thepatcher.module.steady;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * In place of List.iterator() where a loop updates every particle and removes the dead ones. ArrayList moves
 * everything behind each removed one; with thousands of particles that die all the time that costs more than the
 * particles. This one moves each survivor once, and cuts the end off when the loop is over.
 *
 * What is added to the list during the loop is kept, and what the loop sees and the order stay the same.
 */
public final class Sweep<T> implements Iterator<T> {

    /** Not final so that it can be compared inside one game. */
    static boolean enabled = SteadyFrames.enabled("particleSweep");

    private final List<T> list;
    private int next;
    /** Where the next survivor goes. */
    private int kept;
    private boolean pending;
    private T current;

    private Sweep(List<T> list) {
        this.list = list;
    }

    public static <T> Iterator<T> iterator(List<T> list) {
        return enabled && list.getClass() == ArrayList.class ? new Sweep<>(list) : list.iterator();
    }

    @Override
    public boolean hasNext() {
        keep();
        if (next < list.size()) return true;
        if (kept < next && next == list.size()) list.subList(kept, next).clear();
        next = kept;
        return false;
    }

    @Override
    public T next() {
        keep();
        if (next >= list.size()) throw new NoSuchElementException();
        pending = true;
        return current = list.get(next++);
    }

    @Override
    public void remove() {
        if (!pending) throw new IllegalStateException();
        pending = false;
        current = null;
    }

    private void keep() {
        if (!pending) return;
        pending = false;
        // The list was emptied during the loop: a world unloaded.
        if (next > list.size()) {
            kept = next = list.size();
        } else {
            if (kept != next - 1) list.set(kept, current);
            kept++;
        }
        current = null;
    }
}
