package net.minecraft.world;

/** Only what the magnet asks of it; getWorldTime is added by Forge. */
public class WorldProvider {
    public long time;

    public long getWorldTime() {
        return time;
    }
}
