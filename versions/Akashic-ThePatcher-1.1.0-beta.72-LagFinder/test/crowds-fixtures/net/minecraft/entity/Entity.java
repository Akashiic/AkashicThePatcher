package net.minecraft.entity;

import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

public class Entity {
    public World field_70170_p;
    public int field_71093_bK, id;
    public double field_70165_t, field_70163_u, field_70161_v;
    public AxisAlignedBB field_70121_D;
    private boolean field_83001_bt;
    private final DataWatcher watcher = new DataWatcher();

    public int func_145782_y() {
        return id;
    }

    public DataWatcher func_70096_w() {
        return watcher;
    }

    public boolean indestructible() {
        return field_83001_bt;
    }

    /** As in the game. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Entity && ((Entity) other).id == id;
    }

    @Override
    public int hashCode() {
        return id;
    }
}
