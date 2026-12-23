package com.gtnewhorizons.angelica.glsm;

import com.gtnewhorizons.angelica.glsm.stacks.Color4Stack;

import org.lwjgl.opengl.GL11;

public final class GLSMCurrentAttribs {
    private static final Color4Stack NOW = new Color4Stack(4);

    public static Color4Stack getColor() {
        NOW.setRed(GL11.tint[0]);
        NOW.setGreen(GL11.tint[1]);
        NOW.setBlue(GL11.tint[2]);
        NOW.setAlpha(GL11.tint[3]);
        return NOW;
    }
}
