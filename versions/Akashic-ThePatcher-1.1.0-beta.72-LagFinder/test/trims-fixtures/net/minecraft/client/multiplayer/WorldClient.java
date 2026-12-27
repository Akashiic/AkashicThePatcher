package net.minecraft.client.multiplayer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class WorldClient extends net.minecraft.world.World {

    public final List<String> marked = new CopyOnWriteArrayList<String>();

    public void func_147471_g(int x, int y, int z) {
        marked.add(x + " " + y + " " + z);
    }
}
