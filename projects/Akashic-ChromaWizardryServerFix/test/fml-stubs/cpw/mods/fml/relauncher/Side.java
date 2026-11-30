package cpw.mods.fml.relauncher;
/** Test stub of FML's Side. Never shipped. */
public enum Side {
    CLIENT, SERVER;
    public boolean isServer() { return this == SERVER; }
    public boolean isClient() { return this == CLIENT; }
}
