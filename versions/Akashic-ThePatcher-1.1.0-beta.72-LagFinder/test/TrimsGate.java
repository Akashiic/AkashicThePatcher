import java.io.File;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;

import com.akashic.thepatcher.module.trims.TrimTransformer;

import atomicstryker.infernalmobs.client.InfernalMobsClient;
import codechicken.nei.ItemList;
import codechicken.nei.recipe.RecipeHandlerQuery;
import codechicken.nei.recipe.RepairRecipeHandler;
import codechicken.nei.recipe.TemplateRecipeHandler;
import com.gtnewhorizons.angelica.rendering.celeritas.AngelicaChunkBuilderMeshingTask;

import electroblob.wizardry.WizardryUtilities;
import electroblob.wizardry.client.WizardryClientEventHandler;
import electroblob.wizardry.item.ItemWand;
import mekanism.api.MekanismAPI;
import mekanism.client.render.RenderTickHandler;
import mglucas0123.utils.GirlfriendOverlayGui;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

import org.blockartistry.mod.DynSurround.client.fog.BiomeFogColorCalculator;
import org.mtr.mod.resource.CachedResource;
import thaumcraft.client.lib.RenderEventHandler;

/** The changes of module/trims, applied by the real transformer to fixtures with the calls of the mods. */
public final class TrimsGate {

    private static final String[] TARGETS = {"electroblob.wizardry.client.WizardryClientEventHandler", "mekanism.client.render.RenderTickHandler",
        "mglucas0123.utils.GirlfriendOverlayGui", "atomicstryker.infernalmobs.client.InfernalMobsClient",
        "org.blockartistry.mod.DynSurround.client.fog.BiomeFogColorCalculator", "org.mtr.mod.resource.CachedResource",
        "thaumcraft.client.lib.RenderEventHandler", "codechicken.nei.recipe.RepairRecipeHandler",
        "codechicken.nei.recipe.RecipeHandlerQuery", "com.gtnewhorizons.angelica.rendering.celeritas.AngelicaChunkBuilderMeshingTask"};

    public static void main(String[] args) throws Exception {
        final List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        Launch.classLoader = new LaunchClassLoader(path.toArray(new URL[0]));
        Launch.blackboard = new HashMap<>();
        Launch.classLoader.registerTransformer(TrimTransformer.class.getName());
        Thread.currentThread().setContextClassLoader(Launch.classLoader);
        try {
            final Class<?> gate = Class.forName(TrimsGate.class.getName(), true, Launch.classLoader);
            for (String test : new String[] {"shapes", "aims", "overlays", "fog", "resources", "font", "repairs", "broken"}) {
                gate.getMethod(test).invoke(null);
                System.out.println(test + " PASS");
            }
            System.out.println("BETA72_TRIMS PASS java " + System.getProperty("java.version"));
        } catch (InvocationTargetException e) {
            e.getCause().printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static byte[] bytes(String type) throws Exception {
        try (InputStream in = Launch.classLoader.getResourceAsStream(type.replace('.', '/') + ".class")) {
            final java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            for (int one; (one = in.read()) >= 0;) all.write(one);
            return all.toByteArray();
        }
    }

    private static Minecraft game() {
        Minecraft.game = new Minecraft();
        Minecraft.game.field_71439_g = new EntityClientPlayerMP();
        Minecraft.game.field_71441_e = new WorldClient();
        return Minecraft.game;
    }

    public static void shapes() throws Exception {
        final TrimTransformer transformer = new TrimTransformer();
        final byte[] other = bytes("net.minecraft.item.ItemStack");
        for (String name : TARGETS) {
            check(transformer.transform(name, name, other) == other, "another shape comes back untouched: " + name);
            final byte[] own = bytes(name);
            check(transformer.transform(name, name, own) != own, "its own shape is changed: " + name);
            System.setProperty(TrimTransformer.SKIP, "Other," + name.substring(name.lastIndexOf('.') + 1));
            check(transformer.transform(name, name, own) == own, "skipped when asked: " + name);
            System.clearProperty(TrimTransformer.SKIP);
        }
        check(transformer.transform("a.b", "a.b", other) == other, "nobody else is touched");
        final List<String> list = new ArrayList<>();
        System.setProperty(TrimTransformer.DISABLE, "true");
        TrimTransformer.register(list);
        check(list.isEmpty(), "turned off");
        System.clearProperty(TrimTransformer.DISABLE);
        TrimTransformer.register(list);
        check(list.size() == 1, "turned on");
    }

    public static void aims() {
        final EntityClientPlayerMP player = game().field_71439_g;
        final WizardryClientEventHandler wands = new WizardryClientEventHandler();
        for (int held = 0; held < 3; held++) {
            for (int sneak = 0; sneak < 2; sneak++) {
                player.held = held == 0 ? null : new ItemStack(held == 1 ? new Item() : new ItemWand());
                player.sneaks = sneak == 1;
                WizardryUtilities.searches = 0;
                final boolean wand = held == 2 && sneak == 1;
                check(wands.onRenderLivingEvent() == wand, "the pointer is drawn as before");
                check(WizardryUtilities.searches == (wand ? 1 : 0), "only a sneaking player with a wand searches");
            }
        }
        final RenderTickHandler mekanism = new RenderTickHandler();
        check(!mekanism.tickEnd() && player.rays == 0, "no ray without the debug mode");
        MekanismAPI.debug = true;
        check(mekanism.tickEnd() && player.rays == 1, "the debug mode has its text");
        MekanismAPI.debug = false;
    }

    public static void overlays() {
        final Minecraft game = game();
        final InfernalMobsClient infernal = new InfernalMobsClient();
        final Entity one = new Entity(), two = new Entity();
        GirlfriendOverlayGui.there = one;
        InfernalMobsClient.there = two;
        for (int tick = 1; tick <= 3; tick++) {
            game.field_71439_g.field_70173_aa = tick;
            for (int frame = 0; frame < 10; frame++) {
                check(GirlfriendOverlayGui.getPointedAtEntity(null, null, 16) == one, "OreSpawn's creature");
                check(infernal.getEntityCrosshairOver(0, null) == two, "Infernal Mobs' creature: each has its own answer");
            }
            check(GirlfriendOverlayGui.searches == tick && InfernalMobsClient.searches == tick, "one search per tick");
        }
        one.field_70128_L = true;
        check(GirlfriendOverlayGui.getPointedAtEntity(null, null, 16) == null, "a creature that died is not shown");
        GirlfriendOverlayGui.there = null;
        game.field_71439_g.field_70173_aa = 4;
        check(GirlfriendOverlayGui.getPointedAtEntity(null, null, 16) == null, "nobody there");
        check(GirlfriendOverlayGui.getPointedAtEntity(null, null, 16) == null && GirlfriendOverlayGui.searches == 4, "nobody is an answer too");
        game.field_71439_g = new EntityClientPlayerMP();
        game.field_71439_g.field_70173_aa = 4;
        GirlfriendOverlayGui.there = two;
        check(GirlfriendOverlayGui.getPointedAtEntity(null, null, 16) == two, "another player (respawn, dimension) looks again");
        game.field_71439_g = null;
        check(GirlfriendOverlayGui.getPointedAtEntity(null, null, 16) == two, "without a player it runs as before");
    }

    public static void fog() {
        final Minecraft game = game();
        game.field_71441_e.time = 1000;
        final BiomeFogColorCalculator fog = new BiomeFogColorCalculator();
        for (int frame = 0; frame < 50; frame++) fog.calculate();
        check(fog.scans == 1, "one look while nothing changes: " + fog.scans);
        fog.playerX = 5;
        fog.calculate();
        fog.calculate();
        check(fog.scans == 2, "a step looks at once");
        game.field_71441_e.time += 19;
        fog.calculate();
        check(fog.scans == 2, "not yet a second");
        game.field_71441_e.time += 1;
        fog.calculate();
        fog.calculate();
        check(fog.scans == 3, "once a second, for a biome that changed");
        game.field_71441_e.loaded = false;
        fog.playerX = 6;
        for (int frame = 0; frame < 5; frame++) fog.calculate();
        check(fog.scans == 8, "in each frame while a column is missing: " + fog.scans);
        game.field_71441_e.loaded = true;
        for (int frame = 0; frame < 5; frame++) fog.calculate();
        check(fog.scans == 9, "and once more when all are there: " + fog.scans);
        game.field_71441_e = new WorldClient();
        game.field_71441_e.time = 1020;
        fog.calculate();
        check(fog.scans == 10, "another world looks at once");
        game.field_71441_e.time = 3;
        fog.calculate();
        check(fog.scans == 11, "a clock that went back too");
    }

    public static void resources() {
        for (int i = 0; i < 7; i++) CachedResource.ALL.add(new CachedResource());
        for (int tick = 0; tick < 200; tick++) {
            CachedResource.canFetch = false;
            CachedResource.tick();
            check(CachedResource.canFetch, "one resource per tick can be made, as before");
        }
        for (CachedResource resource : CachedResource.ALL) check(resource.rounds == 10, "a round per second: " + resource.rounds);
    }

    public static void font() {
        final RenderEventHandler hud = new RenderEventHandler();
        hud.renderOverlay();
        hud.renderOverlay();
        check(hud.overlays == 2, "the overlay goes on");
    }

    public static void repairs() throws Exception {
        // NEI's own pool has all its threads at work.
        final CountDownLatch end = new CountDownLatch(1);
        ItemList.forkJoinPool = new ForkJoinPool(1);
        ItemList.forkJoinPool.submit(() -> {
            end.await();
            return null;
        });

        final RepairRecipeHandler handler = new RepairRecipeHandler();
        handler.newInstance().loadCraftingRecipes("repair");
        check(RepairRecipeHandler.builds == 0, "a screen never builds the table");
        final Thread worker = new Thread(() -> new RepairRecipeHandler().buildCache());
        worker.start();
        while (RepairRecipeHandler.builds < 1) Thread.sleep(1);
        check(TemplateRecipeHandler.fuels == 1, "the fuels are made first");
        check(RepairRecipeHandler.worker.matches("Akashic-NEI-Ahead-\\d+1"), "the table has threads of its own: " + RepairRecipeHandler.worker);
        final RepairRecipeHandler early = handler.newInstance();
        early.loadCraftingRecipes("repair");
        early.loadCraftingRecipes(new Object());
        early.loadUsageRecipes(new Object());
        check(early.found.isEmpty() && RepairRecipeHandler.builds == 1, "a screen opened meanwhile does not wait");
        final String asked = new RecipeHandlerQuery().getHandlersWithRecipes();
        check(asked.matches("Akashic-NEI-Recipes-\\d+5"), "recipes are found at normal priority: " + asked);
        RepairRecipeHandler.slow.countDown();
        worker.join();
        final RepairRecipeHandler late = handler.newInstance();
        late.loadCraftingRecipes("repair");
        late.loadCraftingRecipes(new Object());
        late.loadUsageRecipes(new Object());
        check(late.found.size() == 3 && RepairRecipeHandler.builds == 1, "afterwards the table is there");
        end.countDown();
    }

    public static void broken() throws Exception {
        final WorldClient world = game().field_71441_e;
        final Block good = new Block(4), bad = new Block(7);
        final AngelicaChunkBuilderMeshingTask task = new AngelicaChunkBuilderMeshingTask(), sound = new AngelicaChunkBuilderMeshingTask();
        bad.fault = new NullPointerException("no machine there (expected here)");
        task.execute(good, bad, good, good, good, bad, bad, good);
        final Block nothing = new Block(0);
        sound.execute(good, nothing, good, good, good, nothing, nothing, good);
        check(task.mesh.equals(sound.mesh), "the others are drawn as if the broken ones were empty: " + task.mesh + " but " + sound.mesh);
        final long end = System.nanoTime() + 10_000_000_000L;
        while (world.marked.size() < 3 && System.nanoTime() < end) Thread.sleep(10);
        check(world.marked.toString().equals("[-3 70 -3, 1 70 -3, 2 70 -3]"), "each is drawn anew once: " + world.marked);
        new AngelicaChunkBuilderMeshingTask().execute(good, bad, good);
        bad.fault = new IllegalStateException("another one (expected here)");
        new AngelicaChunkBuilderMeshingTask().execute(good, bad, good);
        Thread.sleep(1300);
        check(world.marked.size() == 3, "and no more than once");
        final WorldClient next = new WorldClient();
        game().field_71441_e = next;
        new AngelicaChunkBuilderMeshingTask().execute(good, bad, good);
        Thread.sleep(1300);
        check(next.marked.size() == 1 && world.marked.size() == 3, "and once more in another world: " + next.marked);
    }
}
