package Reika.DragonAPI.Instantiable.Effects;

import java.util.ArrayList;
import java.util.List;

import Reika.DragonAPI.Instantiable.Data.Immutable.DecimalPosition;
import net.minecraftforge.common.util.ForgeDirection;

/** Compile-time shape only; DragonAPI supplies the class. */
public class TruncatedCube {
    public double mainSize;
    public double cutSize;

    public TruncatedCube(double cut, double main) {}

    public List<DecimalPosition> getFaceVertices(ForgeDirection face, boolean startCenter, double x, double y, double z) {
        return null;
    }

    public List<ArrayList<DecimalPosition>> getCornerVertices(double x, double y, double z) {
        return null;
    }
}
