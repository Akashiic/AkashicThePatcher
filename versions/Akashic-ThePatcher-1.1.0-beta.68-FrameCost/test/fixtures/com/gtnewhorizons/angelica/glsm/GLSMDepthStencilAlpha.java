package com.gtnewhorizons.angelica.glsm;

import com.gtnewhorizons.angelica.glsm.states.AlphaState;

public final class GLSMDepthStencilAlpha {
    public static boolean isEffectiveAlphaTestEnabled() {
        return false;
    }

    public static AlphaState getEffectiveAlphaState(AlphaState state) {
        return state;
    }
}
