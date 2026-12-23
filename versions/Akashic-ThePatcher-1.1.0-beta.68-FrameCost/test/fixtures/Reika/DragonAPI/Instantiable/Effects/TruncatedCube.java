package Reika.DragonAPI.Instantiable.Effects;

import java.util.ArrayList;
import java.util.List;

import Reika.DragonAPI.Instantiable.Data.Immutable.DecimalPosition;
import net.minecraft.client.renderer.Tessellator;
import net.minecraftforge.common.util.ForgeDirection;

import org.lwjgl.opengl.GL11;

/** The draws of the original: a fan for each face, a triangle for each corner, and lines around them when asked. */
public class TruncatedCube {

    public List<DecimalPosition> getFaceVertices(ForgeDirection face, boolean startCenter, double x, double y, double z) {
        final List<DecimalPosition> list = new ArrayList<>();
        if (startCenter) list.add(new DecimalPosition(x, y, z + face.ordinal()));
        for (int i = 0; i <= 8; i++) {
            list.add(new DecimalPosition(x + Math.cos(i % 8), y + Math.sin(i % 8), z + face.ordinal()));
        }
        return list;
    }

    public List<ArrayList<DecimalPosition>> getCornerVertices(double x, double y, double z) {
        final List<ArrayList<DecimalPosition>> list = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            final ArrayList<DecimalPosition> corner = new ArrayList<>();
            for (int j = 0; j < 3; j++) corner.add(new DecimalPosition(x + i, y + j, z + i * j));
            list.add(corner);
        }
        return list;
    }

    public void render(double x, double y, double z, int c1, int c2, boolean edge, float distance) {
        final Tessellator v5 = Tessellator.field_78398_a;
        final float before = GL11.glGetFloat(2849);
        if (edge) GL11.glLineWidth(Math.max(0.125F, 2.0F - 0.0625F * distance));
        for (int i = 0; i < 6; i++) {
            final ForgeDirection side = ForgeDirection.VALID_DIRECTIONS[i];
            draw(v5, 6, c1, getFaceVertices(side, true, x, y, z));
            if (edge) draw(v5, 2, c2, getFaceVertices(side, false, x, y, z));
        }
        for (List<DecimalPosition> corner : getCornerVertices(x, y, z)) {
            draw(v5, 4, c1, corner);
            if (edge) draw(v5, 2, c2, corner);
        }
        if (edge) GL11.glLineWidth(before);
    }

    private static void draw(Tessellator v5, int mode, int color, List<DecimalPosition> list) {
        v5.func_78371_b(mode);
        v5.func_78384_a(color & 16777215, color >> 24 & 255);
        v5.func_78380_c(240);
        for (DecimalPosition d : list) v5.func_78377_a(d.xCoord, d.yCoord, d.zCoord);
        v5.func_78381_a();
    }
}
