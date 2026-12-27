package net.minecraft.client.renderer;

import java.util.ArrayList;
import java.util.List;

public class Tessellator {

    public final List<String> vertices = new ArrayList<String>();
    private double dx, dy, dz;

    public void func_78373_b(double dx, double dy, double dz) {
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
    }

    public void vertex(int x, int y, int z, RenderBlocks blocks) {
        vertices.add((x + dx) + " " + (y + dy) + " " + (z + dz) + " " + blocks.state());
    }

    public void clear() {
        func_78379_d();
    }

    private void func_78379_d() {
        vertices.clear();
    }

    public String at() {
        return dx + " " + dy + " " + dz;
    }
}
