package net.minecraftforge.oredict;

import net.minecraft.item.ItemStack;

public final class OreDictionary {

    static boolean itemMatches(ItemStack target, ItemStack input, boolean strict) {
        if (input == null && target != null || input != null && target == null) return false;
        return target.func_77973_b() == input.func_77973_b()
            && (target.func_77960_j() == 32767 && !strict || target.func_77960_j() == input.func_77960_j());
    }
}
