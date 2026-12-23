package Reika.DragonAPI.Instantiable.Data.Immutable;

/** Compile-time shape only; DragonAPI supplies the class. */
public class DecimalPosition {
    public final double xCoord;
    public final double yCoord;
    public final double zCoord;

    public DecimalPosition(double x, double y, double z) {
        xCoord = x;
        yCoord = y;
        zCoord = z;
    }
}
