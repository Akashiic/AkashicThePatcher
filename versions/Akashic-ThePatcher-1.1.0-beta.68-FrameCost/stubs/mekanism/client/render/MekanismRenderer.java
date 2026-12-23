package mekanism.client.render;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;

import net.minecraftforge.common.util.ForgeDirection;

/** Compile-time shape only; the mod supplies the class. */
public class MekanismRenderer {
    public static IIcon energyIcon;
    public static IIcon heatIcon;

    public static void renderObject(Model3D object) {}

    public static class Model3D {
        public double minX;
        public double minY;
        public double minZ;
        public double maxX;
        public double maxY;
        public double maxZ;
        public Block baseBlock;

        public void setSideRender(ForgeDirection side, boolean render) {}

        public void setTexture(IIcon icon) {}
    }
}
