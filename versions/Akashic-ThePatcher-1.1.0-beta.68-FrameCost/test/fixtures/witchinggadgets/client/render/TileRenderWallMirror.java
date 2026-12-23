package witchinggadgets.client.render;

import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import witchinggadgets.client.ClientUtilities;
import witchinggadgets.common.blocks.tiles.TileEntityWallMirror;

/** The glass and the frame, with the loop of the mod. */
public class TileRenderWallMirror {
    static int[] n = { -1, -1, -1 };
    static int[] a = { 243, 184, 56 };
    static int[] b = { 99, 69, 6 };
    static int[] w = { 208, 224, 248 };
    public static int[][][] shape = { { n, n, n, n, n, a, b, a }, { n, b, a, n, w, a, b, n }, { a, w, w, b, n, n, n, n },
        { n, a, b, n, n, n, n, n } };

    public void renderTileEntityAt(TileEntityWallMirror tile, double x, double y, double z, float f) {
        final Tessellator tes = Tessellator.field_78398_a;
        ClientUtilities.bindTexture("witchinggadgets:textures/models/glass.png");
        tes.func_78382_b();
        tes.func_78374_a(5.0E-4, 0.0, 0.0, 1, 1);
        tes.func_78381_a();
        ClientUtilities.bindTexture("witchinggadgets:textures/blocks/white.png");
        for (int i = 0; i < shape.length; i++) {
            for (int j = 0; j < shape[i].length; j++) {
                if (shape[i][j][0] != -1) {
                    final double red = shape[i][j][0] / 256.0;
                    final double green = shape[i][j][1] / 256.0;
                    final double blue = shape[i][j][2] / 256.0;
                    GL11.glColor3d(red, green, blue);
                    ClientUtilities.renderPixelBlock(tes, 0.0, i, j, 0.0625, 0.0, 0.0, 1.0, 1.0);
                    ClientUtilities.renderPixelBlock(tes, 0.0, i, 15 - j, 0.0625, 0.0, 0.0, 1.0, 1.0);
                    ClientUtilities.renderPixelBlock(tes, 0.0, 15 - i + 16, j, 0.0625, 0.0, 0.0, 1.0, 1.0);
                    ClientUtilities.renderPixelBlock(tes, 0.0, 15 - i + 16, 15 - j, 0.0625, 0.0, 0.0, 1.0, 1.0);
                    GL11.glColor3d(1.0, 1.0, 1.0);
                }
            }
        }
        for (Object player : tile.getMirroredPlayers()) throw new AssertionError(player);
        // The glass of the next mirror, or a player, comes after the frame.
        tes.func_78382_b();
        tes.func_78374_a(0, 0, 0, 0, 0);
        tes.func_78381_a();
    }
}
