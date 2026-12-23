package com.akashic.thepatcher.module.stalls;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import Reika.ChromatiCraft.Auxiliary.RecipeManagers.CastingRecipe;
import Reika.ChromatiCraft.Auxiliary.RecipeManagers.RecipesCastingTable;
import Reika.DragonAPI.Libraries.ReikaRecipeHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import thaumcraft.api.crafting.CrucibleRecipe;
import thaumcraft.api.crafting.IArcaneRecipe;
import thaumcraft.api.crafting.InfusionRecipe;

/**
 * ChromatiCraft works out the elements of an item from its recipes, and those of each ingredient from theirs. For each one
 * it went through every recipe of the pack, which stopped the game for seconds the first time an item was asked for.
 *
 * Here the recipes are sorted by the item they make. Only the ones that make another item are left out, so ChromatiCraft
 * gets the same recipes in the same order. A sorted list serves one burst of questions: after a second it is made again,
 * so recipes that change are seen. What has no item to be sorted by is always handed over.
 */
public final class RecipeIndex {

    public static final String DISABLE = "akashic.recipeIndex.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);
    private static final long LIFE_NS = 1000000000L;

    private static volatile Sorted crafting, smelting, arcane;
    private static volatile Made casting;

    private RecipeIndex() {}

    /** In the place of ReikaRecipeHelper.getAllRecipesByOutput. */
    public static ArrayList<?> crafting(List<?> recipes, ItemStack output) {
        if (!enabled || recipes == null || item(output) == null) return ReikaRecipeHelper.akashic$original(recipes, output);
        Sorted sorted = crafting;
        if (stale(sorted, recipes, recipes.size())) {
            sorted = new Sorted(recipes, recipes.size());
            for (Object recipe : recipes) sorted.add(recipe, ((IRecipe) recipe).func_77571_b());
            crafting = sorted;
        }
        return ReikaRecipeHelper.akashic$original(sorted.of(output), output);
    }

    /**
     * In ItemElementCalculator.getFromVanillaSmelting: of the list of the furnace, what makes this item. DragonAPI makes that
     * list again each time it is asked for, with a copy of every item in it.
     */
    public static Map<?, ?> smelting(FurnaceRecipes furnace, ItemStack output) {
        if (!enabled || item(output) == null) return furnace.func_77599_b();
        Sorted sorted = smelting;
        if (stale(sorted, furnace, 0)) {
            sorted = new Sorted(furnace, 0);
            final Map<?, ?> all = furnace.func_77599_b();
            for (Object input : all.keySet()) sorted.add(input, furnace.func_151395_a((ItemStack) input));
            smelting = sorted;
        }
        final Map<Object, Object> some = new LinkedHashMap<>();
        for (Object input : sorted.of(output)) some.put(input, furnace.func_151395_a((ItemStack) input));
        return some;
    }

    /** In ItemElementCalculator.getFromThaumCraft. */
    public static List<?> arcane(List<?> recipes, ItemStack output) {
        if (!enabled || recipes == null || item(output) == null) return recipes;
        Sorted sorted = arcane;
        if (stale(sorted, recipes, recipes.size())) {
            sorted = new Sorted(recipes, recipes.size());
            for (Object recipe : recipes) sorted.add(recipe, arcaneOutput(recipe));
            arcane = sorted;
        }
        return sorted.of(output);
    }

    private static ItemStack arcaneOutput(Object recipe) {
        if (recipe instanceof IArcaneRecipe) return ((IArcaneRecipe) recipe).getRecipeOutput();
        if (recipe instanceof CrucibleRecipe) return ((CrucibleRecipe) recipe).getRecipeOutput();
        if (!(recipe instanceof InfusionRecipe)) return null;
        final Object output = ((InfusionRecipe) recipe).getRecipeOutput();
        return output instanceof ItemStack ? (ItemStack) output : null;
    }

    /** In the place of RecipesCastingTable.getAllRecipesMaking: most items have no recipe there. */
    public static ArrayList<?> casting(RecipesCastingTable table, Map<?, ?> recipes, ItemStack output) {
        if (!enabled || item(output) == null) return table.akashic$original(output);
        Made made = casting;
        if (made == null || made.of != table || System.nanoTime() - made.since > LIFE_NS) {
            made = new Made(table);
            for (Object group : recipes.values()) {
                for (Object recipe : (List<?>) group) made.items.add(item(((CastingRecipe) recipe).getOutput()));
            }
            casting = made;
        }
        return made.items.contains(output.func_77973_b()) ? table.akashic$original(output) : new ArrayList<>();
    }

    private static boolean stale(Sorted sorted, Object source, int size) {
        return sorted == null || sorted.source != source || sorted.size != size || System.nanoTime() - sorted.since > LIFE_NS;
    }

    private static Item item(ItemStack stack) {
        return stack == null ? null : stack.func_77973_b();
    }

    /** Things by the item they make, in their order; the ones whose item is not known are among those of every item. */
    private static final class Sorted {
        final Object source;
        final int size;
        final long since = System.nanoTime();
        private final Map<Item, List<Entry>> known = new IdentityHashMap<>();
        private final List<Entry> others = new ArrayList<>();
        private int count;

        Sorted(Object source, int size) {
            this.source = source;
            this.size = size;
        }

        void add(Object thing, ItemStack output) {
            final Item item = item(output);
            List<Entry> list = others;
            if (item != null) {
                list = known.get(item);
                if (list == null) known.put(item, list = new ArrayList<>(2));
            }
            list.add(new Entry(count++, thing));
        }

        List<Object> of(ItemStack output) {
            final List<Entry> mine = known.get(output.func_77973_b());
            final int all = mine == null ? 0 : mine.size();
            final List<Object> list = new ArrayList<>(all + others.size());
            int next = 0;
            for (Entry other : others) {
                while (next < all && mine.get(next).place < other.place) list.add(mine.get(next++).thing);
                list.add(other.thing);
            }
            while (next < all) list.add(mine.get(next++).thing);
            return list;
        }
    }

    private static final class Entry {
        final int place;
        final Object thing;

        Entry(int place, Object thing) {
            this.place = place;
            this.thing = thing;
        }
    }

    private static final class Made {
        final Object of;
        final long since = System.nanoTime();
        final Set<Item> items = new HashSet<>();

        Made(Object of) {
            this.of = of;
        }
    }
}
