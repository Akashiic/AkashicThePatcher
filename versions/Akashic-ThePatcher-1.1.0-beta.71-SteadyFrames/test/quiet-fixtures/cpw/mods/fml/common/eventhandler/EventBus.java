package cpw.mods.fml.common.eventhandler;

public class EventBus {
    private final int busID = 3;

    public void post(Event event) {
        for (IEventListener each : event.getListenerList().getListeners(busID)) each.invoke(event);
    }
}
