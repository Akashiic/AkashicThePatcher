package thaumcraft.api.crafting;

public class InfusionRecipe {
    private final Object output;

    public InfusionRecipe(Object output) {
        this.output = output;
    }

    public Object getRecipeOutput() {
        return output;
    }
}
