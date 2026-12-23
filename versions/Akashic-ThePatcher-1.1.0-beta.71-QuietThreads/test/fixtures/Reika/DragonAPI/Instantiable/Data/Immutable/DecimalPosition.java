package Reika.DragonAPI.Instantiable.Data.Immutable;

public final class DecimalPosition {
    public static int made;
    public final double xCoord, yCoord, zCoord;

    public DecimalPosition(double x, double y, double z) {
        made++;
        xCoord = x;
        yCoord = y;
        zCoord = z;
    }
}
