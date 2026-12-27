package com.seibel.distanthorizons.core.render;

public final class MiraiRendererQuiescence {
    public static boolean active, missing;

    public static boolean isActive() {
        if (missing) throw new NoClassDefFoundError("as in Distant Horizons without Mirai");
        return active;
    }
}
