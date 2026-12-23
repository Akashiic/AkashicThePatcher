package cpw.mods.fml.common.eventhandler;

public enum EventPriority implements IEventListener {
    HIGHEST, HIGH, NORMAL, LOW, LOWEST;

    @Override
    public void invoke(Event event) {}
}
