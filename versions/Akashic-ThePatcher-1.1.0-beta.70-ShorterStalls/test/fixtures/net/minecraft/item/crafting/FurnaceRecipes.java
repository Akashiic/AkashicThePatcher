package net.minecraft.item.crafting;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** As DragonAPI leaves it: the list is a new one, of copies, each time. */
public class FurnaceRecipes {
    private static final FurnaceRecipes instance = new FurnaceRecipes();
    public final Map<Item, ItemStack> smelting = new LinkedHashMap<>();
    public int lists;

    public static FurnaceRecipes func_77602_a() {
        return instance;
    }

    public ItemStack func_151395_a(ItemStack in) {
        final ItemStack out = smelting.get(in.func_77973_b());
        return out == null ? null : out.func_77946_l();
    }

    public Map func_77599_b() {
        lists++;
        final Map<ItemStack, ItemStack> list = new HashMap<>();
        for (Map.Entry<Item, ItemStack> one : smelting.entrySet()) list.put(new ItemStack(one.getKey(), 1, 0), one.getValue().func_77946_l());
        return list;
    }
}
