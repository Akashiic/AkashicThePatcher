package Reika.ChromatiCraft.Magic;

import Reika.DragonAPI.Libraries.Registry.ReikaItemHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.crafting.CrucibleRecipe;
import thaumcraft.api.crafting.IArcaneRecipe;
import thaumcraft.api.crafting.InfusionRecipe;

/** The searches of ChromatiCraft V33b, with what they find in the place of its elements. */
public class ItemElementCalculator {
    public final List<Object> found = new ArrayList<>();

    public List<Object> of(ItemStack is) {
        found.clear();
        getFromVanillaSmelting(is, 0);
        getFromThaumCraft(is, 0);
        return new ArrayList<>(found);
    }

    private void getFromVanillaSmelting(ItemStack is, int step) {
        for (Object o : FurnaceRecipes.func_77602_a().func_77599_b().keySet()) {
            ItemStack in = (ItemStack) o;
            ItemStack out = FurnaceRecipes.func_77602_a().func_151395_a(in);
            if (ReikaItemHelper.matchStacks(is, out)) found.add(in.func_77973_b());
        }
    }

    private void getFromThaumCraft(ItemStack is, int step) {
        for (Object o : ThaumcraftApi.getCraftingRecipes()) {
            if (o instanceof IArcaneRecipe) {
                if (ReikaItemHelper.matchStacks(((IArcaneRecipe) o).getRecipeOutput(), is)) found.add(o);
            } else if (o instanceof CrucibleRecipe) {
                if (ReikaItemHelper.matchStacks(((CrucibleRecipe) o).getRecipeOutput(), is)) found.add(o);
            } else if (o instanceof InfusionRecipe) {
                Object out = ((InfusionRecipe) o).getRecipeOutput();
                if (out instanceof ItemStack && ReikaItemHelper.matchStacks((ItemStack) out, is)) found.add(o);
            }
        }
    }
}
