package cpw.mods.fml.common.eventhandler;

public interface IEventExceptionHandler {
    void handleException(EventBus bus, Event event, IEventListener[] listeners, int index, Throwable error);
}
