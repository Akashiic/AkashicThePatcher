package net.minecraft.util;

public class AxisAlignedBB {
    private final double[] box;

    private AxisAlignedBB(double... box) {
        this.box = box;
    }

    public static AxisAlignedBB func_72330_a(double x, double y, double z, double toX, double toY, double toZ) {
        return new AxisAlignedBB(x, y, z, toX, toY, toZ);
    }

    public boolean func_72326_a(AxisAlignedBB other) {
        for (int i = 0; i < 3; i++) if (other.box[i + 3] <= box[i] || other.box[i] >= box[i + 3]) return false;
        return true;
    }
}
