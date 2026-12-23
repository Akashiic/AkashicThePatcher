package Reika.DragonAPI.Instantiable.Data.Immutable;

public class WorldLocation {
    public final int dimensionID, xCoord, yCoord, zCoord;

    public WorldLocation(int dimension, int x, int y, int z) {
        dimensionID = dimension;
        xCoord = x;
        yCoord = y;
        zCoord = z;
    }

    public double getDistanceTo(double x, double y, double z) {
        return Math.sqrt((x - xCoord) * (x - xCoord) + (y - yCoord) * (y - yCoord) + (z - zCoord) * (z - zCoord));
    }
}
