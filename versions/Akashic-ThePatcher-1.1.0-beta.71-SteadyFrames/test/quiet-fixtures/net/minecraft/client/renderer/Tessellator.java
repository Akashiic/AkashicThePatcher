package net.minecraft.client.renderer;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.opengl.GL11;

/** Writes down what is drawn. */
public class Tessellator {
    public static final Tessellator field_78398_a = new Tessellator();
    public static final List<String> drawn = new ArrayList<>();

    public void func_78371_b(int mode) {
        drawn.add("start " + mode + " width " + GL11.line);
    }

    public void func_78384_a(int color, int alpha) {
        drawn.add("color " + color + " " + alpha);
    }

    public void func_78380_c(int light) {
        drawn.add("light " + light);
    }

    public void func_78377_a(double x, double y, double z) {
        drawn.add(x + " " + y + " " + z);
    }

    public int func_78381_a() {
        drawn.add("end");
        return 0;
    }
}
