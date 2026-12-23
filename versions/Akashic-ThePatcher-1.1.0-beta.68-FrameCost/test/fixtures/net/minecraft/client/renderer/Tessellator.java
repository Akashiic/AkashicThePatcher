package net.minecraft.client.renderer;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.opengl.GL11;

/** The calls of the game's Tessellator, with the fields that GpuMesh reads. */
public class Tessellator {
    public static final Tessellator field_78398_a = new Tessellator();
    private double field_78408_v;
    private double field_78407_w;
    private double field_78417_x;
    private boolean field_78415_z;
    protected List<double[]> vertices = new ArrayList<>();
    private double[] color;
    private double[] normal;

    public void func_78382_b() {
        func_78371_b(7);
    }

    public void func_78371_b(int mode) {
        if (field_78415_z) throw new IllegalStateException("Already tesselating!");
        field_78415_z = true;
        vertices = new ArrayList<>();
        color = null;
        normal = null;
    }

    public void func_78375_b(float x, float y, float z) {
        normal = new double[] { x, y, z };
    }

    public void func_78373_b(double x, double y, double z) {
        field_78408_v = x;
        field_78407_w = y;
        field_78417_x = z;
    }

    public void func_78376_a(int red, int green, int blue) {
        color = new double[] { red / 255.0, green / 255.0, blue / 255.0 };
    }

    public void func_78374_a(double x, double y, double z, double u, double v) {
        if (!field_78415_z) throw new IllegalStateException("Not tesselating!");
        x += field_78408_v;
        y += field_78407_w;
        z += field_78417_x;
        if (normal != null) {
            vertices.add(new double[] { x, y, z, u, v, color == null ? -1 : color[0], color == null ? -1 : color[1],
                color == null ? -1 : color[2], normal[0], normal[1], normal[2] });
            return;
        }
        vertices.add(color == null ? new double[] { x, y, z, u, v }
            : new double[] { x, y, z, u, v, color[0], color[1], color[2] });
    }

    public int func_78381_a() {
        if (!field_78415_z) throw new IllegalStateException("Not tesselating!");
        field_78415_z = false;
        GL11.draw(vertices);
        return 0;
    }
}
