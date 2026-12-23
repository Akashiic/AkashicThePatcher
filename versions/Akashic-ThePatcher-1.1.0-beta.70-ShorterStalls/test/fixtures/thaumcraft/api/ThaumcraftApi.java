package thaumcraft.api;

import java.util.ArrayList;
import java.util.List;

public class ThaumcraftApi {
    private static final ArrayList<Object> recipes = new ArrayList<>();

    public static List getCraftingRecipes() {
        return recipes;
    }
}
