package witchinggadgets.client;

import net.minecraft.client.renderer.Tessellator;

public class ClientUtilities {
    public static void bindTexture(String texture) {}

    /** The same six faces, one draw for each. */
    public static void renderPixelBlock(Tessellator tes, double x, double y, double z, double pixelLength, double uMin,
        double vMin, double uMax, double vMax) {
        final double x0 = x * pixelLength, x1 = (x + 1.0) * pixelLength;
        final double y0 = y * pixelLength, y1 = (y + 1.0) * pixelLength;
        final double z0 = z * pixelLength, z1 = (z + 1.0) * pixelLength;
        face(tes, x0, y0, z0, uMin, vMin, x1, y0, z0, uMax, vMin, x1, y0, z1, uMax, vMax, x0, y0, z1, uMin, vMax);
        face(tes, x0, y1, z0, uMin, vMin, x0, y1, z1, uMin, vMax, x1, y1, z1, uMax, vMax, x1, y1, z0, uMax, vMin);
        face(tes, x0, y0, z0, uMin, vMin, x0, y1, z0, uMin, vMax, x1, y1, z0, uMax, vMax, x1, y0, z0, uMax, vMin);
        face(tes, x0, y0, z1, uMin, vMin, x1, y0, z1, uMax, vMin, x1, y1, z1, uMax, vMax, x0, y1, z1, uMin, vMax);
        face(tes, x0, y0, z0, uMin, vMin, x0, y0, z1, uMax, vMin, x0, y1, z1, uMax, vMax, x0, y1, z0, uMin, vMax);
        face(tes, x1, y0, z0, uMin, vMin, x1, y1, z0, uMin, vMax, x1, y1, z1, uMax, vMax, x1, y0, z1, uMax, vMin);
    }

    private static void face(Tessellator tes, double... at) {
        tes.func_78382_b();
        for (int i = 0; i < 20; i += 5) tes.func_78374_a(at[i], at[i + 1], at[i + 2], at[i + 3], at[i + 4]);
        tes.func_78381_a();
    }
}
