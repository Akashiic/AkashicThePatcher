package net.minecraftforge.oredict;

import java.util.List;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

/** How Forge 1614 compares. */
public class ShapedOreRecipe implements IRecipe {

    private final Object[] input;
    private final int width;
    private final int height;

    public ShapedOreRecipe(int width, int height, Object[] input) {
        this.width = width;
        this.height = height;
        this.input = input;
    }

    public Object[] getInput() {
        return input;
    }

    @Override
    public boolean func_77569_a(InventoryCrafting grid, World world) {
        for (int x = 0; x <= 3 - width; x++) {
            for (int y = 0; y <= 3 - height; ++y) {
                if (check(grid, x, y, false) || check(grid, x, y, true)) return true;
            }
        }
        return false;
    }

    private boolean check(InventoryCrafting grid, int startX, int startY, boolean mirror) {
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                final int subX = x - startX, subY = y - startY;
                Object target = null;
                if (subX >= 0 && subY >= 0 && subX < width && subY < height) {
                    target = input[(mirror ? width - subX - 1 : subX) + subY * width];
                }
                final ItemStack slot = grid.func_70463_b(x, y);
                if (target instanceof ItemStack) {
                    if (!OreDictionary.itemMatches((ItemStack) target, slot, false)) return false;
                } else if (target instanceof List) {
                    boolean matched = false;
                    for (Object one : (List<?>) target) matched |= OreDictionary.itemMatches((ItemStack) one, slot, false);
                    if (!matched) return false;
                } else if (target == null && slot != null) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public ItemStack func_77572_b(InventoryCrafting grid) {
        return null;
    }

    @Override
    public int func_77570_a() {
        return input.length;
    }

    @Override
    public ItemStack func_77571_b() {
        return null;
    }
}
