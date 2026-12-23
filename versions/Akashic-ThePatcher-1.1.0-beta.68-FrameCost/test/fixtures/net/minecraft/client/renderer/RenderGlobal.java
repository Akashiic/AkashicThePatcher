package net.minecraft.client.renderer;

import java.util.Set;
import java.util.TreeSet;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.IWorldAccess;

/** Writes down the sections it is asked to build again, as Angelica's does: those of the block and its neighbours. */
public class RenderGlobal implements IWorldAccess {
    public final Set<String> sections = new TreeSet<String>();
    public int asked;

    @Override
    public void func_147588_b(int x, int y, int z) {
        asked++;
        for (int sx = x - 1 >> 4; sx <= x + 1 >> 4; sx++) {
            for (int sy = y - 1 >> 4; sy <= y + 1 >> 4; sy++) {
                for (int sz = z - 1 >> 4; sz <= z + 1 >> 4; sz++) sections.add(sx + " " + sy + " " + sz);
            }
        }
    }

    @Override public void func_147586_a(int x, int y, int z) {}
    @Override public void func_147585_a(int a, int b, int c, int d, int e, int f) {}
    @Override public void func_72704_a(String s, double x, double y, double z, float a, float b) {}
    @Override public void func_85102_a(EntityPlayer p, String s, double x, double y, double z, float a, float b) {}
    @Override public void func_72708_a(String s, double x, double y, double z, double a, double b, double c) {}
    @Override public void func_72703_a(Entity e) {}
    @Override public void func_72709_b(Entity e) {}
    @Override public void func_72702_a(String s, int x, int y, int z) {}
    @Override public void func_82746_a(int a, int x, int y, int z, int b) {}
    @Override public void func_72706_a(EntityPlayer p, int a, int x, int y, int z, int b) {}
    @Override public void func_147587_b(int a, int x, int y, int z, int b) {}
    @Override public void func_147584_b() {}
}
