package com.akashic.thepatcher.module.steady;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.world.World;

import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

/**
 * The game looks for a crafting recipe by asking each one, in order, and it looks again each time that a slot of the grid
 * changes. The pack has 25,000 recipes. A shift-click on the result takes one item from each slot, up to nine looks for each
 * thing made, all in one frame on the thread of the game and again on the one of the server: blocks out of nine stacks of
 * ingots are 576 looks.
 *
 * The loop of the game stays as it is, and so do its order and whatever a server puts around it. Two answers come faster:
 *
 *   A recipe of the four kinds of the game and of Forge fits only a grid with as many full slots as it has ingredients.
 *   A grid that holds what it held a moment ago, only less of it, gets the recipe of a moment ago: those before it in the
 *   list still say no, and the recipe itself is asked again. This does not apply to items with data of their own.
 *
 * Machines and workbenches of eight mods have loops of their own over the same list. Those get the first of the two, by open
 * and fits: see SteadyTransformer.
 *
 * One of these for each thread that looks.
 */
public final class RecipeLooks {

    /** Not final so that it can be compared inside one game. */
    static boolean enabled = SteadyFrames.enabled("recipeLooks");

    private static final int NOT_KNOWN = -1;
    private static final int LIVE = -2;
    private static final int SLOTS = 9;
    /** How long an answer is good for: what a mod's recipe looks at besides the grid can change. */
    private static final long KEEP = 1000L * 1000 * 1000;

    private static final ThreadLocal<RecipeLooks> OWN = new ThreadLocal<RecipeLooks>() {
        @Override
        protected RecipeLooks initialValue() {
            return new RecipeLooks();
        }
    };

    private boolean busy;
    private int next;
    private boolean known;
    private boolean found;

    // The grid of this look. A recipe reads it by row and column up to 3 x 3, or slot by slot.
    private int square;
    private int slots;
    private boolean plain;
    private final Item[] items = new Item[SLOTS];
    private final int[] damages = new int[SLOTS];
    private final int[] sizes = new int[SLOTS];
    private InventoryCrafting grid;
    private World world;

    // The last answer, and the grid that got it.
    private boolean answered;
    private long answeredAt;
    /** Where the recipe is in the list, or the length of the list if there was none. */
    private int answer;
    private IRecipe recipe;
    private final Item[] oldItems = new Item[SLOTS];
    private final int[] oldDamages = new int[SLOTS];
    private final int[] oldSizes = new int[SLOTS];
    private InventoryCrafting oldGrid;
    private World oldWorld;

    // The loop of a mod: which recipe of the list comes next, and the grid once it is counted.
    private int modNext;
    private InventoryCrafting modGrid;
    private int modSquare;
    private int modSlots;

    // How many ingredients each recipe of the list has.
    private IRecipe[] counted = new IRecipe[0];
    private byte[] counts = new byte[0];

    RecipeLooks() {}

    /** At the start of a look. Null while this is off. */
    public static RecipeLooks begin(InventoryCrafting grid, World world) {
        if (!enabled || grid == null) return null;
        RecipeLooks own = OWN.get();
        // A recipe that looks for another recipe.
        if (own.busy) own = new RecipeLooks();
        own.start(grid, world, System.nanoTime());
        return own;
    }

    void start(InventoryCrafting grid, World world, long now) {
        busy = true;
        next = 0;
        found = false;
        this.grid = grid;
        this.world = world;
        square = square(grid);
        final int length = grid.func_70302_i_();
        slots = 0;
        plain = length <= SLOTS;
        for (int i = 0; i < length; i++) {
            final ItemStack stack = grid.func_70301_a(i);
            if (stack != null) {
                slots++;
                if (stack.field_77990_d != null) plain = false;
            }
            if (i < SLOTS) {
                items[i] = stack == null ? null : stack.func_77973_b();
                damages[i] = stack == null ? 0 : stack.func_77960_j();
                sizes[i] = stack == null ? 0 : stack.field_77994_a;
            }
        }
        for (int i = length; i < SLOTS; i++) {
            items[i] = null;
            damages[i] = 0;
            sizes[i] = 0;
        }
        known = answered && plain && grid == oldGrid && world == oldWorld && now - answeredAt < KEEP && Arrays.equals(items, oldItems)
            && Arrays.equals(damages, oldDamages) && noMore();
    }

    private static int square(InventoryCrafting grid) {
        int full = 0;
        for (int column = 0; column < 3; column++) {
            for (int row = 0; row < 3; row++) {
                if (grid.func_70463_b(column, row) != null) full++;
            }
        }
        return full;
    }

    private boolean noMore() {
        for (int i = 0; i < SLOTS; i++) {
            if (sizes[i] > oldSizes[i]) return false;
        }
        return true;
    }

    /** Where in the list the game begins: at the answer, if there is one for this grid. */
    public int from() {
        next = known ? answer : 0;
        return next;
    }

    /** Before the game asks the next recipe of the list: false if the answer is known to be no. */
    public boolean asks(IRecipe candidate) {
        final int index = next++;
        if (known) {
            // The one that fitted is asked again; should it say no, the look goes on from there.
            if (index == answer && candidate == recipe) return true;
            known = false;
        }
        final int count = count(index, candidate);
        return count == NOT_KNOWN || (count == LIVE ? inputs(candidate) == slots : count == square);
    }

    /** After the game asked it. */
    public boolean said(IRecipe candidate, boolean fits) {
        if (fits) {
            found = true;
            if (!known) remember(next - 1, candidate, System.nanoTime());
        } else if (known) {
            known = false;
        }
        return fits;
    }

    /** At the end of a look, with the length of the list. */
    public void end(int length) {
        // Through the whole list without one that fits.
        if (!known && !found && next == length) remember(length, null, System.nanoTime());
        grid = null;
        world = null;
        modGrid = null;
        busy = false;
    }

    /** At the start of a method of a mod that goes through the list. */
    public static void open() {
        final RecipeLooks own = OWN.get();
        own.modNext = 0;
        own.modGrid = null;
    }

    /** What the loop of a mod asks each recipe of the list, instead of asking the recipe itself. */
    public static boolean fits(IRecipe candidate, InventoryCrafting grid, World world) {
        if (!enabled || grid == null) return candidate.func_77569_a(grid, world);
        final RecipeLooks own = OWN.get();
        if (own.modGrid != grid) own.count(grid);
        final int index = own.modNext++;
        final int count = own.count(index, candidate);
        if (count != NOT_KNOWN) {
            return (count == LIVE ? inputs(candidate) == own.modSlots : count == own.modSquare) && candidate.func_77569_a(grid, world);
        }
        final boolean fits = candidate.func_77569_a(grid, world);
        // The recipe of a mod may have gone through the list itself.
        if (own.modNext != index + 1 || own.modGrid != grid) {
            own.modNext = index + 1;
            own.modGrid = null;
        }
        return fits;
    }

    private void count(InventoryCrafting grid) {
        modGrid = grid;
        modSquare = square(grid);
        modSlots = 0;
        for (int i = grid.func_70302_i_() - 1; i >= 0; i--) {
            if (grid.func_70301_a(i) != null) modSlots++;
        }
    }

    private void remember(int index, IRecipe fitting, long now) {
        answered = plain;
        if (!plain) return;
        answer = index;
        recipe = fitting;
        answeredAt = now;
        oldGrid = grid;
        oldWorld = world;
        System.arraycopy(items, 0, oldItems, 0, SLOTS);
        System.arraycopy(damages, 0, oldDamages, 0, SLOTS);
        System.arraycopy(sizes, 0, oldSizes, 0, SLOTS);
    }

    /** The list of this kind of recipe belongs to it and can be changed by others, so it is read each time. */
    private static int inputs(IRecipe candidate) {
        return ((ShapelessOreRecipe) candidate).getInput().size();
    }

    /** Most answers come from here without a look at the recipe itself: 25,000 of them are spread all over the memory. */
    private int count(int index, IRecipe candidate) {
        if (index >= counted.length) {
            final int length = Math.max(1024, index + (index >> 1) + 1);
            counted = Arrays.copyOf(counted, length);
            counts = Arrays.copyOf(counts, length);
        }
        if (counted[index] != candidate) {
            counted[index] = candidate;
            counts[index] = (byte) ingredients(candidate);
        }
        return counts[index];
    }

    /** How many full slots a grid needs for this recipe, LIVE or NOT_KNOWN: only for these very classes, not for those made from them. */
    static int ingredients(IRecipe candidate) {
        if (candidate == null) return NOT_KNOWN;
        final Class<?> type = candidate.getClass();
        if (type == ShapelessOreRecipe.class) return LIVE;
        if (type == ShapelessRecipes.class) return Math.min(candidate.func_77570_a(), 100);
        final Object[] inputs;
        if (type == ShapedRecipes.class) {
            inputs = shaped((ShapedRecipes) candidate);
            if (inputs == null) return NOT_KNOWN;
        } else if (type == ShapedOreRecipe.class) {
            inputs = ((ShapedOreRecipe) candidate).getInput();
        } else {
            return NOT_KNOWN;
        }
        int count = 0;
        for (Object input : inputs) {
            if (input == null) continue;
            // Forge lets anything else pass for an empty slot.
            if (!(input instanceof ItemStack) && !(input instanceof List)) return NOT_KNOWN;
            count++;
        }
        return Math.min(count, 100);
    }

    /** What the recipe needs. Forge makes the field public, the plain game does not. */
    private static Object[] shaped(ShapedRecipes recipe) {
        if (INPUTS == null) return null;
        try {
            return (Object[]) INPUTS.get(recipe);
        } catch (IllegalAccessException error) {
            return null;
        }
    }

    private static final Field INPUTS = inputs();

    private static Field inputs() {
        try {
            final Field field = ShapedRecipes.class.getDeclaredField("field_77574_d");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException | RuntimeException error) {
            return null;
        }
    }
}
