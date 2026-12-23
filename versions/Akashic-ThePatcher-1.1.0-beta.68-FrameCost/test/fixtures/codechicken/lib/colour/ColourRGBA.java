package codechicken.lib.colour;

public class ColourRGBA extends Colour {
    private final int rgba;

    public ColourRGBA(double red, double green, double blue, double alpha) {
        rgba = (int) (255 * red) << 24 | (int) (255 * green) << 16 | (int) (255 * blue) << 8 | (int) (255 * alpha);
    }

    @Override
    public int rgba() {
        return rgba;
    }
}
