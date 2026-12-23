package thaumcraft.api.crafting;

import net.minecraft.item.ItemStack;

public class CrucibleRecipe {
    private final ItemStack output;

    public CrucibleRecipe(ItemStack output) {
        this.output = output;
    }

    public ItemStack getRecipeOutput() {
        return output;
    }
}
