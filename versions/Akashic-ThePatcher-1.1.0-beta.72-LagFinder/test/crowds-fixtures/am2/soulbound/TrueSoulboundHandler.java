package am2.soulbound;

import net.minecraft.inventory.Container;

public class TrueSoulboundHandler {
    private static boolean isVirtualNetworkContainer(Container container) {
        if (container == null) return false;
        String cls = container.getClass().getName();
        if (cls.startsWith("appeng.") || cls.startsWith("thaumicenergistics.") || cls.startsWith("com.glodblock.")) return true;
        try {
            container.getClass().getMethod("getItemMonitor");
            return true;
        } catch (Throwable error) {
            return false;
        }
    }

    public static boolean ask(Container container) {
        return isVirtualNetworkContainer(container);
    }
}
