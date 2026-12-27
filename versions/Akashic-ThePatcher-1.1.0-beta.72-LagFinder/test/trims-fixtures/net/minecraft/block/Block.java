package net.minecraft.block;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;

/** Draws a number of vertices, or fails in the middle of them. */
public class Block {

    public final int vertices;
    public RuntimeException fault;

    public Block(int vertices) {
        this.vertices = vertices;
    }

    public String func_149739_a() {
        return "tile.test" + vertices;
    }

    public void render(RenderBlocks blocks, Tessellator tessellator, int x, int y, int z) {
        blocks.func_147757_a("another picture");
        blocks.turn(3);
        tessellator.func_78373_b(-(x & ~15) + 0.5, -(y & ~15), -(z & ~15));
        for (int i = 0; i < vertices; i++) {
            if (fault != null && i == vertices / 2) throw fault;
            tessellator.vertex(x, y, z, blocks);
        }
        tessellator.func_78373_b(-(x & ~15), -(y & ~15), -(z & ~15));
        blocks.func_147771_a();
        blocks.turn(0);
    }
}
