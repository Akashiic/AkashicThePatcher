package com.gtnewhorizon.gtnhlib.client.renderer;

import java.util.List;

import net.minecraft.client.renderer.Tessellator;

/** Keeps the vertices of a capture. */
public class DirectTessellator extends Tessellator {
    List<double[]> captured() {
        return vertices;
    }
}
