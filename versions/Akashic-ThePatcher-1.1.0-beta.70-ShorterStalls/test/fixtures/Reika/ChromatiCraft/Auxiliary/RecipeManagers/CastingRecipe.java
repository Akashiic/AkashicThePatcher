package Reika.ChromatiCraft.Auxiliary.RecipeManagers;

import net.minecraft.item.ItemStack;

public class CastingRecipe {
    private final ItemStack output;

    public CastingRecipe(ItemStack output) {
        this.output = output;
    }

    public final ItemStack getOutput() {
        return output.func_77946_l();
    }
}
