package net.minecraftforge.oredict;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

/** How Forge 1614 compares. */
public class ShapelessOreRecipe implements IRecipe {

    private final ArrayList<Object> input;

    public ShapelessOreRecipe(ArrayList<Object> input) {
        this.input = input;
    }

    public ArrayList<Object> getInput() {
        return input;
    }

    @Override
    public boolean func_77569_a(InventoryCrafting grid, World world) {
        final ArrayList<Object> required = new ArrayList<>(input);
        for (int x = 0; x < grid.func_70302_i_(); x++) {
            final ItemStack slot = grid.func_70301_a(x);
            if (slot == null) continue;
            boolean inRecipe = false;
            for (Iterator<Object> it = required.iterator(); it.hasNext();) {
                boolean match = false;
                final Object next = it.next();
                if (next instanceof ItemStack) {
                    match = OreDictionary.itemMatches((ItemStack) next, slot, false);
                } else {
                    for (Object one : (List<?>) next) match |= OreDictionary.itemMatches((ItemStack) one, slot, false);
                }
                if (match) {
                    inRecipe = true;
                    it.remove();
                    break;
                }
            }
            if (!inRecipe) return false;
        }
        return required.isEmpty();
    }

    @Override
    public ItemStack func_77572_b(InventoryCrafting grid) {
        return null;
    }

    @Override
    public int func_77570_a() {
        return input.size();
    }

    @Override
    public ItemStack func_77571_b() {
        return null;
    }
}
