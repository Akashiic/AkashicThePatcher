package kamkeel.npcs.controllers.data.attribute.requirement.types;

import java.util.concurrent.atomic.AtomicInteger;

/** The order of CustomNPC+ 1.10.2, with a web site that takes its time and does not know everybody. */
public class SoulbindRequirement {

    public final AtomicInteger asks = new AtomicInteger();

    public String getTooltipValue(String id) {
        return this.getUsernameFromUUID(id);
    }

    private String getUsernameFromUUID(String id) {
        asks.incrementAndGet();
        try {
            Thread.sleep(300);
        } catch (InterruptedException stop) {
            return "null";
        }
        return id.equals("nobody") ? "null" : "name of " + id;
    }
}
