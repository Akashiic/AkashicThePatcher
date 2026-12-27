package codechicken.nei.recipe;

public abstract class TemplateRecipeHandler {

    public static int fuels;

    public static void findFuelsOnceParallel() {
        fuels++;
    }
}
