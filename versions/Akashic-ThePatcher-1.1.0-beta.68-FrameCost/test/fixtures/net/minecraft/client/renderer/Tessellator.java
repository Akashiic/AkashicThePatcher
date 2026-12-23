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
    private int mode;
    private int tint;
    private int brightness;
    /** For each draw: mode (triangles for a fan, lines for a loop), color with opacity, brightness. */
    public static final List<String> kinds = new ArrayList<>();

    public void func_78382_b() {
        func_78371_b(7);
    }

    public void func_78371_b(int mode) {
        if (field_78415_z) throw new IllegalStateException("Already tesselating!");
        field_78415_z = true;
        vertices = new ArrayList<>();
        color = null;
        this.mode = mode;
        tint = brightness = 0;
    }

    public void func_78384_a(int rgb, int alpha) {
        tint = alpha << 24 | rgb;
    }

    public void func_78380_c(int light) {
        brightness = light;
    }

    public void func_78377_a(double x, double y, double z) {
        func_78374_a(x, y, z, 0, 0);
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
        vertices.add(color == null ? new double[] { x, y, z, u, v }
            : new double[] { x, y, z, u, v, color[0], color[1], color[2] });
    }

    public int func_78381_a() {
        if (!field_78415_z) throw new IllegalStateException("Not tesselating!");
        field_78415_z = false;
        if (mode == 6) {
            final List<double[]> fan = vertices;
            vertices = new ArrayList<>();
            for (int i = 2; i < fan.size(); i++) {
                vertices.add(fan.get(0));
                vertices.add(fan.get(i - 1));
                vertices.add(fan.get(i));
            }
        }
        if (mode == 2) {
            final List<double[]> loop = vertices;
            vertices = new ArrayList<>();
            for (int i = 0; i < loop.size(); i++) {
                final double[] from = loop.get((i + loop.size() - 1) % loop.size());
                if (java.util.Arrays.equals(from, loop.get(i))) continue;
                vertices.add(from);
                vertices.add(loop.get(i));
            }
        }
        final String kind = (mode == 6 ? 4 : mode == 2 ? 1 : mode) + " " + Integer.toHexString(tint) + " " + brightness
            + " " + GL11.width;
        for (int i = 0; i < vertices.size(); i++) kinds.add(kind);
        GL11.draw(vertices);
        return 0;
    }
}
