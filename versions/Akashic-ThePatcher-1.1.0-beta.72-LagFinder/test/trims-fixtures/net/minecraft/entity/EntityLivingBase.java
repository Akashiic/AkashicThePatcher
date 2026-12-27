package net.minecraft.entity;

import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;

public class EntityLivingBase extends Entity {

    public boolean sneaks;
    public ItemStack held;
    public int rays;

    public boolean func_70093_af() {
        return sneaks;
    }

    public ItemStack func_70694_bm() {
        return held;
    }

    public MovingObjectPosition func_70614_a(double range, float partial) {
        rays++;
        return new MovingObjectPosition();
    }
}
