package codechicken.lib.colour;

/** Compile-time shape only; the mod supplies the class. */
public class ColourRGBA extends Colour {
    public ColourRGBA(double red, double green, double blue, double alpha) {}

    @Override
    public int rgba() {
        return 0;
    }
}
