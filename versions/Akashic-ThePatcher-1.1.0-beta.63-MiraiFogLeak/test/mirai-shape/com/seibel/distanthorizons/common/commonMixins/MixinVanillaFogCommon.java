package com.seibel.distanthorizons.common.commonMixins;

/** The answer is set by the gate. */
public final class MixinVanillaFogCommon {
    public static boolean cancel;

    public static boolean cancelFog() {
        return cancel;
    }
}
