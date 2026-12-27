package net.minecraft.entity.item;

import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public class EntityItem extends Entity {
    public static int complaints;
    public boolean dead;

    public ItemStack func_92059_d() {
        final ItemStack stack = func_70096_w().func_82710_f(10);
        if (stack != null) return stack;
        complaints++;
        return new ItemStack(new Item());
    }
}
