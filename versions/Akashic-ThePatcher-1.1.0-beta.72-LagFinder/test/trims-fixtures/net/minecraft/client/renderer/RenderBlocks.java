package net.minecraft.client.renderer;

import net.minecraft.block.Block;

public class RenderBlocks {

    private int field_147867_u;
    private boolean field_152631_f = true;
    public int angelica$other = 5;
    private final Tessellator tessellator;
    private String picture;

    public RenderBlocks() {
        this(null);
    }

    public RenderBlocks(Tessellator tessellator) {
        this.tessellator = tessellator;
    }

    public void func_147757_a(String picture) {
        this.picture = picture;
    }

    public void func_147771_a() {
        picture = null;
    }

    public void turn(int turn) {
        field_147867_u = turn;
        field_152631_f = turn == 0;
    }

    public String state() {
        return picture + field_147867_u + field_152631_f + angelica$other;
    }

    public boolean func_147805_b(Block block, int x, int y, int z) {
        block.render(this, tessellator, x, y, z);
        return true;
    }
}
