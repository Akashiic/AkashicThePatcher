package Reika.DragonAPI.Libraries.Registry;

import net.minecraft.item.ItemStack;

public class ReikaItemHelper {
    public static boolean matchStacks(ItemStack a, ItemStack b) {
        if (a == null || b == null || a.func_77973_b() != b.func_77973_b()) return false;
        return a.func_77960_j() == b.func_77960_j() || a.func_77960_j() == 32767 || b.func_77960_j() == 32767;
    }
}
