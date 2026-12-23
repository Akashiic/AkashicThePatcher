package com.akashic.thepatcher.module.framecost;

import java.util.ArrayList;
import java.util.List;

import Reika.DragonAPI.Instantiable.Data.Immutable.DecimalPosition;
import Reika.DragonAPI.Instantiable.Effects.TruncatedCube;
import net.minecraft.client.renderer.Tessellator;
import net.minecraftforge.common.util.ForgeDirection;

import org.lwjgl.opengl.GL11;

/**
 * The small cubes that fly around the altars and crystals of ChromatiCraft. Each one took 14 draws, one for each face and
 * corner, or 28 with its outline, and an altar has up to 84 of them. A cube is now one draw, with the same triangles in the
 * same order and color, and its outline another one. The lines of the back, which were drawn between the faces, are now
 * drawn after them.
 */
public final class CubeFaces {

    public static final String DISABLE = "akashic.cubeFaces.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private CubeFaces() {}

    /** TruncatedCube.render; false when the original has to draw it. */
    public static boolean draw(TruncatedCube cube, double x, double y, double z, int color, int lines, boolean outline,
        float distance) {
        if (!enabled) return false;
        final List<ArrayList<DecimalPosition>> corners = cube.getCornerVertices(x, y, z);
        final Tessellator out = start(GL11.GL_TRIANGLES, color);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            final List<DecimalPosition> fan = cube.getFaceVertices(side, true, x, y, z);
            for (int i = 2; i < fan.size(); i++) {
                vertex(out, fan.get(0));
                vertex(out, fan.get(i - 1));
                vertex(out, fan.get(i));
            }
        }
        for (int i = 0; i < corners.size(); i++) {
            final List<DecimalPosition> corner = corners.get(i);
            for (int j = 0; j < corner.size(); j++) vertex(out, corner.get(j));
        }
        out.func_78381_a();
        if (!outline) return true;

        final float width = GL11.glGetFloat(GL11.GL_LINE_WIDTH);
        GL11.glLineWidth(Math.max(0.125F, 2.0F - 0.0625F * distance));
        start(GL11.GL_LINES, lines);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) loop(out, cube.getFaceVertices(side, false, x, y, z));
        for (int i = 0; i < corners.size(); i++) loop(out, corners.get(i));
        out.func_78381_a();
        GL11.glLineWidth(width);
        return true;
    }

    private static Tessellator start(int mode, int color) {
        final Tessellator out = Tessellator.field_78398_a;
        out.func_78371_b(mode);
        out.func_78384_a(color & 0xFFFFFF, color >>> 24);
        out.func_78380_c(240);
        return out;
    }

    /** The lines of a GL_LINE_LOOP, without the empty one when the first point is there again at the end. */
    private static void loop(Tessellator out, List<DecimalPosition> points) {
        DecimalPosition last = points.get(points.size() - 1);
        for (int i = 0; i < points.size(); i++) {
            final DecimalPosition at = points.get(i);
            if (at.xCoord != last.xCoord || at.yCoord != last.yCoord || at.zCoord != last.zCoord) {
                vertex(out, last);
                vertex(out, at);
            }
            last = at;
        }
    }

    private static void vertex(Tessellator out, DecimalPosition at) {
        out.func_78377_a(at.xCoord, at.yCoord, at.zCoord);
    }
}
