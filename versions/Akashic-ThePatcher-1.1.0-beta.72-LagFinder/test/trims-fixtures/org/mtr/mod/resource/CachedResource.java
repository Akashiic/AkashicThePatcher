package org.mtr.mod.resource;

import java.util.ArrayList;

public class CachedResource {

    public static final ArrayList<CachedResource> ALL = new ArrayList<CachedResource>();
    public static boolean canFetch;
    public int rounds;

    public static void tick() {
        canFetch = true;
        ALL.forEach(resource -> resource.rounds++);
    }
}
