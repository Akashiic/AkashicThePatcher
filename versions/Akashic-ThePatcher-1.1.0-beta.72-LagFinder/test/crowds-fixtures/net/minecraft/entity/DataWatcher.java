package net.minecraft.entity;

import net.minecraft.item.ItemStack;

public class DataWatcher {
    ItemStack stack;

    public ItemStack func_82710_f(int slot) {
        if (slot != 10) throw new IllegalArgumentException();
        return stack;
    }

    public void set(ItemStack stack) {
        this.stack = stack;
    }
}
