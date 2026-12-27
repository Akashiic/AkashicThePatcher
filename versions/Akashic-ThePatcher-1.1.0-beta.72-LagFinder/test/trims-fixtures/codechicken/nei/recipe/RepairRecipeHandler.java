package codechicken.nei.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;

import codechicken.nei.ItemList;

public class RepairRecipeHandler extends TemplateRecipeHandler {

    private static List<String> cachedRecipes;
    public static volatile int builds;
    public static volatile String worker;
    public static CountDownLatch slow = new CountDownLatch(1);
    public final List<String> found = new ArrayList<String>();

    public void buildCache() {
        if (cachedRecipes == null) {
            final List<String> made = new ArrayList<String>();
            try {
                ItemList.forkJoinPool.submit(() -> {
                    worker = Thread.currentThread().getName() + Thread.currentThread().getPriority();
                    builds++;
                    slow.await();
                    return made.add("pick");
                }).get();
            } catch (InterruptedException | ExecutionException e) {
                throw new AssertionError(e);
            }
            cachedRecipes = made;
        }
    }

    public RepairRecipeHandler newInstance() {
        if (cachedRecipes == null) buildCache();
        return new RepairRecipeHandler();
    }

    public void loadCraftingRecipes(String id) {
        found.addAll(cachedRecipes);
    }

    public void loadCraftingRecipes(Object result) {
        for (String recipe : cachedRecipes) found.add(recipe);
    }

    public void loadUsageRecipes(Object ingredient) {
        for (String recipe : cachedRecipes) found.add(recipe);
    }
}
