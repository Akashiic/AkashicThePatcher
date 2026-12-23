package am2;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Same field and call as Ars Magica 2's. */
public class AMEventHandler {
    public static Map<String, Integer> slowedEntitiesUUIDs = new HashMap<String, Integer>();
    public String asked;

    public boolean onEntityLiving(UUID id) {
        return slowedEntitiesUUIDs.containsKey(asked = id.toString());
    }
}
