package net.minecraft.world;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;

public class World {
    public final WorldProvider field_73011_w;
    public boolean field_72995_K;
    public List field_147482_g = new ArrayList();
    public List field_72996_f = new ArrayList();
    public long time;
    public int light = 0, searches;
    public boolean day;
    /** Blocks to send. */
    public int marks;

    public World(WorldProvider provider) {
        field_73011_w = provider;
    }

    public long func_82737_E() {
        return time;
    }

    public int func_72957_l(int x, int y, int z) {
        return light;
    }

    public boolean func_72935_r() {
        return day;
    }

    public void func_147471_g(int x, int y, int z) {
        marks++;
    }

    public List func_72872_a(Class type, AxisAlignedBB box) {
        searches++;
        final List found = new ArrayList();
        for (Object each : field_72996_f) {
            if (type.isInstance(each) && ((Entity) each).field_70121_D.func_72326_a(box)) found.add(each);
        }
        return found;
    }
}
