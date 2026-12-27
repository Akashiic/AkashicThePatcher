package com.gtnewhorizons.angelica.rendering.celeritas;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;

public class AngelicaChunkBuilderMeshingTask {

    public final List<String> mesh = new ArrayList<String>();

    /** The blocks one after the other in a row that crosses a border of sections below zero. */
    public void execute(Block... row) {
        final Tessellator tessellator = new Tessellator();
        final RenderBlocks renderer = new RenderBlocks(tessellator);
        for (int i = 0; i < row.length; i++) {
            tessellator.func_78373_b(-(i - 4 & ~15), -64, 16);
            drawBlock(row[i], i - 4, 70, -3, 0, tessellator, renderer);
            mesh.addAll(tessellator.vertices);
            tessellator.clear();
            mesh.add("end " + renderer.state() + " " + tessellator.at());
        }
    }

    private void drawBlock(Block block, int x, int y, int z, int pass, Tessellator tessellator, RenderBlocks renderBlocks) {
        try {
            renderBlocks.func_147805_b(block, x, y, z);
        } finally {
            pass++;
        }
    }
}
