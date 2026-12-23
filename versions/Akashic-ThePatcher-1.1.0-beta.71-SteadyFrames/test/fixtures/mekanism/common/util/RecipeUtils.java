package mekanism.common.util;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

/** The loop of Mekanism as it is, over a list of the test. */
public class RecipeUtils {

    public static List<IRecipe> all;

    public static IRecipe getRecipeFromGrid(InventoryCrafting inv, World world) {
        for (IRecipe recipe : new ArrayList<IRecipe>(all)) {
            if (recipe.func_77569_a(inv, world)) {
                return recipe;
            }
        }
        return null;
    }
}
