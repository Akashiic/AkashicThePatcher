package Reika.ChromatiCraft.Auxiliary.RecipeManagers;

import Reika.DragonAPI.Libraries.Registry.ReikaItemHelper;
import java.util.ArrayList;
import java.util.HashMap;
import net.minecraft.item.ItemStack;

/** As in ChromatiCraft V33b. */
public class RecipesCastingTable {
    public static final RecipesCastingTable instance = new RecipesCastingTable();
    private final HashMap<String, ArrayList<CastingRecipe>> recipes = new HashMap<>();
    public int searches;

    public void add(String type, CastingRecipe recipe) {
        if (!recipes.containsKey(type)) recipes.put(type, new ArrayList<CastingRecipe>());
        recipes.get(type).add(recipe);
    }

    public ArrayList<CastingRecipe> getAllRecipesMaking(ItemStack result) {
        searches++;
        ArrayList<CastingRecipe> li = new ArrayList<>();
        for (ArrayList<CastingRecipe> ir : this.recipes.values()) {
            for (CastingRecipe r : ir) {
                if (ReikaItemHelper.matchStacks(result, r.getOutput())
                    && (result.field_77990_d == null || ItemStack.func_77970_a(result, r.getOutput()))) li.add(r);
            }
        }
        return li;
    }
}
