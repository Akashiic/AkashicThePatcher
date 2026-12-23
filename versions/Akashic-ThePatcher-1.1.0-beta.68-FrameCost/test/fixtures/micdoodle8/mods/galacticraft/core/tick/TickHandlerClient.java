package micdoodle8.mods.galacticraft.core.tick;

public class TickHandlerClient {
    public Class<?> onRenderTick(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }
}
