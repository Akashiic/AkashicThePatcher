package Reika.DragonAPI.Libraries;

import Reika.DragonAPI.Libraries.Registry.ReikaItemHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;

/** As in DragonAPI V33b. */
public class ReikaRecipeHelper {
    public static ArrayList<IRecipe> getAllRecipesByOutput(List<IRecipe> in, ItemStack out) {
        ArrayList<IRecipe> li = new ArrayList<>();
        for (IRecipe ir : in) {
            if (ReikaItemHelper.matchStacks(ir.func_77571_b(), out)) li.add(ir);
        }
        return li;
    }
}
