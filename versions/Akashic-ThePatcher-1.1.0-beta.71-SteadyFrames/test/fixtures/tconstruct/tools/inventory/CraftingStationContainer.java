package tconstruct.tools.inventory;

import java.util.List;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

/** The loop of Tinkers' Construct as it is, over a list of the test: it asks the last recipe first. */
public class CraftingStationContainer {

    public List<IRecipe> recipes;
    public InventoryCrafting craftMatrix;
    public World worldObj;
    private IRecipe lastRecipe;

    public IRecipe look() {
        return findMatchingRecipeCached();
    }

    private IRecipe findMatchingRecipeCached() {
        final IRecipe cached = lastRecipe;
        if (cached != null && cached.func_77569_a(craftMatrix, worldObj)) {
            return cached;
        }
        lastRecipe = null;
        for (int i = 0; i < recipes.size(); i++) {
            final IRecipe recipe = recipes.get(i);
            if (recipe.func_77569_a(craftMatrix, worldObj)) {
                lastRecipe = recipe;
                return recipe;
            }
        }
        return null;
    }
}
