package com.gtnewhorizons.angelica.config;

public final class AngelicaConfig {
    public static boolean enableEntityBatching = true;
    public static boolean enableTESRProviderDispatch = true;
    public static boolean replay;

    public static boolean entityShadowReplayEnabled() {
        return replay;
    }
}
