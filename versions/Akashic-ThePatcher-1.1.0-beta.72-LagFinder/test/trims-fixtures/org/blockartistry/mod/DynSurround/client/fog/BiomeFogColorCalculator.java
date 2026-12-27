package org.blockartistry.mod.DynSurround.client.fog;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

public class BiomeFogColorCalculator {

    protected boolean doScan = true;
    protected int posX;
    public int playerX;
    public int scans;

    public Object calculate() {
        final World world = Minecraft.func_71410_x().field_71441_e;
        doScan |= posX != playerX;
        if (doScan) {
            doScan = false;
            posX = playerX;
            scans++;
            for (int x = -1; x <= 1; x++) doScan = doScan | world.func_72899_e(x, 0, 0);
        }
        return null;
    }
}
