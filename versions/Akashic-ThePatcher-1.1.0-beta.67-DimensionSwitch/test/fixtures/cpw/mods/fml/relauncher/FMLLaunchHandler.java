package cpw.mods.fml.relauncher;

/** The side that the gate runs as. */
public final class FMLLaunchHandler {

    public static Side side() {
        return Side.valueOf(System.getProperty("gate.side"));
    }
}
