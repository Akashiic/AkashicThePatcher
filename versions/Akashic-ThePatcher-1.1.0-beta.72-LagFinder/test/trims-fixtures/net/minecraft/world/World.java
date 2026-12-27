package net.minecraft.world;

public class World {

    public long time;
    public boolean loaded = true;
    public int asked;

    public long func_82737_E() {
        return time;
    }

    public boolean func_72899_e(int x, int y, int z) {
        asked++;
        return loaded;
    }
}
