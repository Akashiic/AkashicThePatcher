package flaxbeard.thaumicexploration.data;

import java.util.HashMap;
import java.util.Map;

import thaumcraft.api.aspects.AspectList;

public class BoundJarNetworkManager {
    private static final Map<String, AspectList> ALL = new HashMap<>();

    public static AspectList getAspect(String network) {
        AspectList list = ALL.get(network);
        if (list == null) ALL.put(network, list = new AspectList());
        return list;
    }
}
