package cpw.mods.fml.common.eventhandler;

public class Event {
    public static int made;
    public Boolean result;

    public Event() {
        made++;
    }

    public ListenerList getListenerList() {
        return null;
    }
}
