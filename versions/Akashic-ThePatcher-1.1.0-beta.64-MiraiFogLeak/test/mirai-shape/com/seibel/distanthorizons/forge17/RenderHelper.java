package com.seibel.distanthorizons.forge17;

import com.seibel.distanthorizons.common.commonMixins.MixinVanillaFogCommon;
import com.seibel.distanthorizons.lwjgl.LWJGLServiceProvider;

/** The fog methods of Mirai 1.0-BETA (TEOF 7.6); the glFogf calls are left out. */
public final class RenderHelper {
    public static void enableFog() {
        LWJGLServiceProvider.LWJGL.glEnable(2912);
    }

    public static void disableFogDuringSetup() {
        if (!MixinVanillaFogCommon.cancelFog()) {
            return;
        }
        LWJGLServiceProvider.LWJGL.glDisable(2912);
    }
}
