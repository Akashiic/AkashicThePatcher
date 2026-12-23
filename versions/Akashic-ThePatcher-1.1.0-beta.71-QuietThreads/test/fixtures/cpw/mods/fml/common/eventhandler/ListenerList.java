package cpw.mods.fml.common.eventhandler;

import java.util.Arrays;

/** Another array after each registration, like the one of Forge. */
public class ListenerList {
    private final IEventListener[][] lists = {{}, {}, {}, {}};

    public IEventListener[] getListeners(int id) {
        return lists[id];
    }

    public void add(int id, IEventListener... more) {
        final IEventListener[] old = lists[id], now = Arrays.copyOf(old, old.length + more.length);
        System.arraycopy(more, 0, now, old.length, more.length);
        lists[id] = now;
    }

    public void removeLast(int id) {
        lists[id] = Arrays.copyOf(lists[id], lists[id].length - 1);
    }
}
