package codechicken.nei.recipe;

import java.util.concurrent.ExecutionException;

import codechicken.nei.ItemList;

public class RecipeHandlerQuery {

    public String getHandlersWithRecipes() throws InterruptedException, ExecutionException {
        return ItemList.forkJoinPool.submit(() -> Thread.currentThread().getName() + Thread.currentThread().getPriority()).get();
    }
}
