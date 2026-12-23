package Reika.DragonAPI.Instantiable.Effects;

import java.util.ArrayList;
import java.util.List;

import Reika.DragonAPI.Instantiable.Data.Immutable.DecimalPosition;
import com.akashic.thepatcher.module.framecost.CubeFaces;
import net.minecraftforge.common.util.ForgeDirection;

/** A cube with cut corners: six sides of eight points, a fan with the first one again at the end, and eight triangles. */
public class TruncatedCube {
    private static final int[][] AROUND = {{-1, -2}, {1, -2}, {2, -1}, {2, 1}, {1, 2}, {-1, 2}, {-2, 1}, {-2, -1}, {-1, -2}};
    public double mainSize;
    public double cutSize;
    private List<ArrayList<DecimalPosition>> corners;

    public TruncatedCube(double cut, double main) {
        mainSize = main;
        cutSize = cut;
    }

    public TruncatedCube cache(double x, double y, double z) {
        corners = getCornerVertices(x, y, z);
        return this;
    }

    private DecimalPosition point(double x, double y, double z, int... code) {
        final double[] at = {x, y, z};
        for (int i = 0; i < 3; i++) {
            final double size = Math.abs(code[i]) == 2 ? mainSize : cutSize;
            if (code[i] > 0) at[i] = at[i] + size;
            if (code[i] < 0) at[i] = at[i] - size;
        }
        return new DecimalPosition(at[0], at[1], at[2]);
    }

    private static int[] place(int axis, int side, int a, int b) {
        return axis == 0 ? new int[] {side, a, b} : axis == 1 ? new int[] {a, side, b} : new int[] {a, b, side};
    }

    public List<DecimalPosition> getFaceVertices(ForgeDirection face, boolean startCenter, double x, double y, double z) {
        final int axis = new int[] {1, 1, 2, 2, 0, 0}[face.ordinal()], side = (face.ordinal() & 1) == 0 ? -2 : 2;
        final List<DecimalPosition> list = new ArrayList<>();
        if (startCenter) list.add(point(x, y, z, place(axis, side, 0, 0)));
        for (int[] at : AROUND) list.add(point(x, y, z, place(axis, side, at[0], at[1])));
        return list;
    }

    public List<ArrayList<DecimalPosition>> getCornerVertices(double x, double y, double z) {
        if (corners != null) return corners;
        final List<ArrayList<DecimalPosition>> list = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            final int a = (i & 1) == 0 ? 1 : -1, b = (i & 2) == 0 ? 1 : -1, c = (i & 4) == 0 ? 1 : -1;
            final ArrayList<DecimalPosition> corner = new ArrayList<>();
            corner.add(point(x, y, z, 2 * a, 2 * b, c));
            corner.add(point(x, y, z, 2 * a, b, 2 * c));
            corner.add(point(x, y, z, a, 2 * b, 2 * c));
            list.add(corner);
        }
        return list;
    }

    /** As it is after beta.68. */
    public void render(double x, double y, double z, int c1, int c2, boolean edge, float distance) {
        CubeFaces.draw(this, x, y, z, c1, c2, edge, distance);
    }
}
