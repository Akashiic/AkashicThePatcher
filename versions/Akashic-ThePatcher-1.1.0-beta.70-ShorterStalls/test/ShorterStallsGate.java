import Reika.ChromatiCraft.Auxiliary.RecipeManagers.CastingRecipe;
import Reika.ChromatiCraft.Auxiliary.RecipeManagers.RecipesCastingTable;
import Reika.ChromatiCraft.Auxiliary.Render.FullScreenOverlayRenderer;
import Reika.ChromatiCraft.Magic.ItemElementCalculator;
import Reika.ChromatiCraft.Registry.CrystalElement;
import Reika.ChromatiCraft.World.IWG.PylonGenerator;
import Reika.DragonAPI.Instantiable.Data.Immutable.WorldLocation;
import Reika.DragonAPI.Libraries.ReikaRecipeHelper;
import com.akashic.thepatcher.module.stalls.FieldLookups;
import com.akashic.thepatcher.module.stalls.NearestPylons;
import com.akashic.thepatcher.module.stalls.PillarScans;
import com.akashic.thepatcher.module.stalls.RecipeIndex;
import com.akashic.thepatcher.module.stalls.SoundOpens;
import com.akashic.thepatcher.module.stalls.StallTransformer;
import com.rwtema.extrautils.tileentity.enderconstructor.TileEnderPillar;
import ic2.core.util.ReflectionUtil;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.locks.LockSupport;
import javax.sound.sampled.AudioFormat;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.chunk.IChunkProvider;
import org.lwjgl.openal.AL10;
import paulscode.sound.FilenameURL;
import paulscode.sound.ICodec;
import paulscode.sound.Library;
import paulscode.sound.SoundBuffer;
import paulscode.sound.SoundSystem;
import paulscode.sound.SoundSystemConfig;
import paulscode.sound.SoundSystemException;
import paulscode.sound.Source;
import paulscode.sound.libraries.LibraryLWJGLOpenAL;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.crafting.CrucibleRecipe;
import thaumcraft.api.crafting.InfusionRecipe;

/**
 * The real sound library of the game, with a sound card that does nothing and a codec that takes its time; and the searches of
 * the mods, copied into fixtures, whose answers with and without the changes must be the same.
 */
public final class ShorterStallsGate {

    private static final int DECODE_MS = 150;

    public static void main(String[] args) throws Exception {
        final List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        Launch.classLoader = new LaunchClassLoader(path.toArray(new URL[0]));
        Launch.blackboard = new HashMap<>();
        Launch.classLoader.registerTransformer(StallTransformer.class.getName());
        Thread.currentThread().setContextClassLoader(Launch.classLoader);
        try {
            final Class<?> gate = Class.forName(ShorterStallsGate.class.getName(), true, Launch.classLoader);
            for (String test : new String[] {"shapes", "sounds", "recipes", "fields", "pylons", "pillars"}) {
                gate.getMethod(test).invoke(null);
                System.out.println(test + " PASS");
            }
            System.out.println("SHORTER_STALLS_GATE PASS java " + System.getProperty("java.version"));
        } catch (InvocationTargetException e) {
            e.getCause().printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    public static void shapes() throws Exception {
        final StallTransformer transformer = new StallTransformer();
        final byte[] other;
        try (InputStream in = Launch.classLoader.getResourceAsStream("paulscode/sound/SoundBuffer.class")) {
            final java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            for (int one; (one = in.read()) >= 0;) all.write(one);
            other = all.toByteArray();
        }
        for (String name : new String[] {"paulscode.sound.SoundSystem",
            "net.minecraft.client.audio.SoundManager$SoundSystemStarterThread", "paulscode.sound.libraries.LibraryLWJGLOpenAL",
            "Reika.DragonAPI.Libraries.ReikaRecipeHelper", "Reika.ChromatiCraft.Magic.ItemElementCalculator", "ic2.core.util.ReflectionUtil",
            "Reika.ChromatiCraft.Auxiliary.RecipeManagers.RecipesCastingTable", "Reika.ChromatiCraft.Auxiliary.Render.FullScreenOverlayRenderer",
            "com.rwtema.extrautils.tileentity.enderconstructor.TileEnderPillar", "some.other.Type"}) {
            check(transformer.transform(name, name, other) == other, "another shape comes back untouched: " + name);
        }
    }

    // Sounds

    /** As the one Hodgepodge puts in the place of the library of the game. */
    public static final class LibraryOnTop extends LibraryLWJGLOpenAL {
        public LibraryOnTop() throws SoundSystemException {}

        @Override
        public boolean loadSound(FilenameURL sound) {
            return super.loadSound(sound);
        }
    }

    public static final class SlowCodec implements ICodec {
        static final List<String> decoded = java.util.Collections.synchronizedList(new ArrayList<String>());
        private String name;

        @Override
        public void reverseByteOrder(boolean reverse) {}

        @Override
        public boolean initialize(URL url) {
            name = new File(url.getPath()).getName();
            return true;
        }

        @Override
        public boolean initialized() {
            return true;
        }

        @Override
        public SoundBuffer read() {
            return readAll();
        }

        @Override
        public SoundBuffer readAll() {
            // The sound library interrupts its thread to wake it, and decoding takes its time all the same. The sixth is a long one.
            final long end = System.nanoTime() + (name.startsWith("6") ? 10 : 1) * DECODE_MS * 1000000L;
            while (System.nanoTime() < end) LockSupport.parkNanos(end - System.nanoTime());
            decoded.add(name);
            if (name.startsWith("bad")) return null;
            return new SoundBuffer(new byte[2 * Integer.parseInt(name.replaceAll("\\D", ""))], getAudioFormat());
        }

        @Override
        public boolean endOfStream() {
            return true;
        }

        @Override
        public void cleanup() {}

        @Override
        public AudioFormat getAudioFormat() {
            return new AudioFormat(22050, 16, 1, true, false);
        }
    }

    public static void sounds() throws Exception {
        SoundSystemConfig.setCodec("slow", SlowCodec.class);
        for (Class<?> library : new Class<?>[] {LibraryOnTop.class, LibraryLWJGLOpenAL.class}) {
            final double before = play(library, false), after = play(library, true);
            check(before >= DECODE_MS * 0.8, "without the change the game decodes: " + before);
            check(after < DECODE_MS * 0.5, "the game does not wait for a sound: " + after);
            System.out.printf("  %s: longest wait %.0f ms before, %.1f ms after%n", library.getSimpleName(), before, after);
        }
    }

    /** Five new sounds, one of them broken and one twice, each with the flush of Dynamic Surroundings. @return the longest wait */
    private static double play(Class<?> library, boolean enabled) throws Exception {
        SoundOpens.enabled = enabled;
        SoundOpens.opened = 0;
        SlowCodec.decoded.clear();
        AL10.UPLOADED.clear();
        SoundSystemConfig.addLibrary(library);
        // The one of the game, which has its own answer to what is playing.
        final Constructor<?> maker = Class.forName("net.minecraft.client.audio.SoundManager$SoundSystemStarterThread").getDeclaredConstructors()[0];
        maker.setAccessible(true);
        final Object[] nothing = new Object[maker.getParameterTypes().length];
        final SoundSystem system = (SoundSystem) maker.newInstance(nothing);
        Thread.sleep(300);
        long worst = 0;
        final String[] files = {"1.slow", "2.slow", "bad3.slow", "4.slow", "2.slow", "5.slow"};
        for (int i = 0; i < files.length; i++) {
            final long start = System.nanoTime();
            start(system, "source" + i, files[i]);
            // On the next tick the game moves the listener and, because of Dynamic Surroundings, throws away what is not playing.
            system.setListenerPosition(i, 0, 0);
            for (int k = 0; k <= i; k++) if (!system.playing("source" + k)) system.removeSource("source" + k);
            worst = Math.max(worst, System.nanoTime() - start);
        }
        for (int wait = 0; wait < 100 && AL10.UPLOADED.size() < 4; wait++) Thread.sleep(50);
        Thread.sleep(200);
        check(AL10.UPLOADED.equals(Arrays.asList(2, 4, 8, 10)), "all the sounds arrive, in order: " + AL10.UPLOADED);
        final Field in = SoundSystem.class.getDeclaredField("soundLibrary");
        in.setAccessible(true);
        final Set<?> sources = new HashSet<>(((Library) in.get(system)).getSources().keySet());
        check(sources.containsAll(Arrays.asList("source0", "source1", "source3", "source4", "source5")), "and their sources: " + sources);
        for (int i = 0; i < files.length; i++) check(system.playing("source" + i) == (i != 2), "all but the broken one play: " + i);
        final List<String> once = new ArrayList<>(SlowCodec.decoded);
        check(once.equals(Arrays.asList("1.slow", "2.slow", "bad3.slow", "4.slow", "5.slow")), "each one is decoded once: " + once);
        check(SoundOpens.opened == (enabled ? 5 : 0) && SoundOpens.enabled == enabled, "by the thread of the library: " + SoundOpens.opened);

        // One that is known plays while a new one is decoded; and the new one, stopped meanwhile, stays stopped.
        start(system, "new", "6.slow");
        system.stop("new");
        start(system, "again", "1.slow");
        if (enabled) {
            final boolean early = !SlowCodec.decoded.contains("6.slow");
            check(state(system, "again"), "a known sound plays at once");
            check(early, "a known sound does not wait for a new one");
        }
        for (int wait = 0; wait < 100 && AL10.UPLOADED.size() < 5; wait++) Thread.sleep(50);
        Thread.sleep(200);
        check(state(system, "again") && !state(system, "new"), "a sound that was stopped does not play");
        check(!system.playing("new") && system.playing("again"), "and the game knows it");
        system.cleanup();
        SoundSystemConfig.removeLibrary(library);
        return worst / 1e6;
    }

    private static void start(SoundSystem system, String source, String file) throws Exception {
        system.newSource(false, source, new URL("file:/" + file), file, false, 0, 0, 0, 0, 0);
        system.play(source);
        system.CommandQueue(null);
    }

    /** Whether the sound card is playing it. */
    private static boolean state(SoundSystem system, String source) throws Exception {
        final Field in = SoundSystem.class.getDeclaredField("soundLibrary");
        in.setAccessible(true);
        final Source found = ((Library) in.get(system)).getSources().get(source);
        return found != null && found.playing();
    }

    // Recipes

    private static final class Made implements IRecipe {
        ItemStack output;

        Made(ItemStack output) {
            this.output = output;
        }

        @Override
        public boolean func_77569_a(InventoryCrafting table, World world) {
            return false;
        }

        @Override
        public ItemStack func_77572_b(InventoryCrafting table) {
            return output;
        }

        @Override
        public int func_77570_a() {
            return 1;
        }

        @Override
        public ItemStack func_77571_b() {
            return output;
        }
    }

    @SuppressWarnings("unchecked")
    public static void recipes() throws Exception {
        final Random random = new Random(1);
        final Item[] items = new Item[40];
        for (int i = 0; i < items.length; i++) items[i] = new Item();
        final List<IRecipe> crafting = new ArrayList<>();
        final List<Object> arcane = ThaumcraftApi.getCraftingRecipes();
        for (int i = 0; i < 600; i++) {
            crafting.add(new Made(i % 9 == 0 ? null : stack(random, items)));
            arcane.add(i % 7 == 0 ? new Object() : i % 3 == 0 ? new CrucibleRecipe(stack(random, items))
                : new InfusionRecipe(i % 5 == 0 ? "a tag" : stack(random, items)));
            if (i < 100) RecipesCastingTable.instance.add("type" + i % 4, new CastingRecipe(new ItemStack(items[random.nextInt(8)], 1, i % 3)));
        }
        for (Item item : items) if (random.nextInt(4) != 0) FurnaceRecipes.func_77602_a().smelting.put(item, stack(random, items));
        same(crafting, items);
        check(answers(crafting, items, false).toString().length() > 1000, "there is something to find");

        FurnaceRecipes.func_77602_a().lists = RecipesCastingTable.instance.searches = 0;
        answers(crafting, items, true);
        // One list per second at most, instead of one per question; and no search at the table for what it does not make.
        check(FurnaceRecipes.func_77602_a().lists <= 2, "the list of the furnace is made once: " + FurnaceRecipes.func_77602_a().lists);
        check(RecipesCastingTable.instance.searches == 8 * 4, "searches at the casting table: " + RecipesCastingTable.instance.searches);

        // One more recipe is seen at once, and one that changes is seen a second later.
        final Made late = new Made(new ItemStack(items[3], 1, 0));
        crafting.add(late);
        check(ReikaRecipeHelper.getAllRecipesByOutput(crafting, new ItemStack(items[3], 1, 0)).contains(late), "a new recipe");
        late.output = new ItemStack(items[4], 1, 0);
        FurnaceRecipes.func_77602_a().smelting.clear();
        FurnaceRecipes.func_77602_a().smelting.put(items[1], new ItemStack(items[2], 1, 0));
        Thread.sleep(1100);
        check(ReikaRecipeHelper.getAllRecipesByOutput(crafting, new ItemStack(items[4], 1, 0)).contains(late), "a changed recipe");
        same(crafting, items);
        check(ReikaRecipeHelper.getAllRecipesByOutput(crafting, null).isEmpty(), "nothing makes nothing");
    }

    private static ItemStack stack(Random random, Item[] items) {
        return new ItemStack(items[random.nextInt(items.length)], 1, random.nextInt(5) == 0 ? 32767 : random.nextInt(3));
    }

    private static void same(List<IRecipe> crafting, Item[] items) {
        final List<List<?>> before = answers(crafting, items, false), after = answers(crafting, items, true);
        check(before.equals(after), "the same recipes, in the same order");
    }

    private static List<List<?>> answers(List<IRecipe> crafting, Item[] items, boolean enabled) {
        RecipeIndex.enabled = enabled;
        final List<List<?>> answers = new ArrayList<>();
        final ItemElementCalculator elements = new ItemElementCalculator();
        for (Item item : items) {
            for (int metadata : new int[] {0, 1, 2, 32767}) {
                final ItemStack asked = new ItemStack(item, 1, metadata);
                answers.add(ReikaRecipeHelper.getAllRecipesByOutput(crafting, asked));
                answers.add(RecipesCastingTable.instance.getAllRecipesMaking(asked));
                // The list of the furnace has no order of its own.
                final List<Object> found = elements.of(asked);
                final Set<Object> smelted = new HashSet<>();
                while (!found.isEmpty() && found.get(0) instanceof Item) smelted.add(found.remove(0));
                answers.add(Arrays.<Object>asList(smelted));
                answers.add(found);
            }
        }
        RecipeIndex.enabled = true;
        return answers;
    }

    // Fields

    static class Machine {
        private short facing;
        static int shared;
    }

    static class Grinder extends Machine {
        private boolean active;
        private int facing;
    }

    static class Crusher extends Grinder {}

    public static void fields() {
        for (int round = 0; round < 50; round++) {
            for (Class<?> type : new Class<?>[] {Machine.class, Grinder.class, Crusher.class}) {
                for (String name : new String[] {"facing", "active", "shared", "missing"}) {
                    FieldLookups.enabled = false;
                    final Field before = ReflectionUtil.getFieldRecursive(type, name);
                    FieldLookups.enabled = true;
                    ReflectionUtil.lookups = 0;
                    final Field after = ReflectionUtil.getFieldRecursive(type, name);
                    check(before == null ? after == null : before.equals(after), type + " " + name + ": " + before + " " + after);
                    check(ReflectionUtil.lookups == (round == 0 || before == null ? 1 : 0), "looked up once: " + type + " " + name);
                }
            }
        }
    }

    // Pylons

    private abstract static class Flat extends World {
        private Flat() {
            super(null, null, null, (WorldProvider) null, null);
        }
    }

    public static final class Place extends Flat {
        @Override
        protected IChunkProvider func_72970_h() {
            return null;
        }

        @Override
        protected int func_152379_p() {
            return 0;
        }

        @Override
        public Entity func_73045_a(int id) {
            return null;
        }
    }

    public static final class Land extends WorldProvider {
        @Override
        public String func_80007_l() {
            return "Land";
        }
    }

    private static World world(int dimension, boolean remote) throws Exception {
        final Field own = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        own.setAccessible(true);
        final sun.misc.Unsafe unsafe = (sun.misc.Unsafe) own.get(null);
        final World world = (World) unsafe.allocateInstance(Place.class);
        final WorldProvider provider = (WorldProvider) unsafe.allocateInstance(Land.class);
        provider.field_76574_g = dimension;
        unsafe.putObject(world, unsafe.objectFieldOffset(World.class.getDeclaredField("field_73011_w")), provider);
        unsafe.putBoolean(world, unsafe.objectFieldOffset(World.class.getDeclaredField("field_72995_K")), remote);
        return world;
    }

    public static void pylons() throws Exception {
        final Random random = new Random(2);
        final World[] worlds = {world(0, true), world(7, true), world(9, true)};
        final CrystalElement[] colors = CrystalElement.values();
        for (int i = 0; i < 1500; i++) pylon(random, colors[i % 15], i % 3 == 0 ? 7 : 0);
        final FullScreenOverlayRenderer overlay = new FullScreenOverlayRenderer();
        final Field searches = NearestPylons.class.getDeclaredField("searches");
        searches.setAccessible(true);
        int asked = 0;
        for (double speed : new double[] {0, 0.05, 0.6, 30}) {
            double x = 0, y = 80, z = 0;
            for (int step = 0; step < 6000; step++) {
                x += (random.nextDouble() - 0.4) * speed;
                y += (random.nextDouble() - 0.5) * speed / 9;
                z += (random.nextDouble() - 0.5) * speed;
                final World world = worlds[step / 2500];
                if (step % 1000 == 500) {
                    final CrystalElement color = colors[random.nextInt(15)];
                    pylon(random, color, 0);
                    final Collection<PylonGenerator.PylonEntry> all = PylonGenerator.instance.of(color, null);
                    all.remove(PylonGenerator.instance.getNearestPylonSpawn(world, x, y, z, color));
                    pylon(random, color, 0);
                }
                final CrystalElement color = colors[step % 16];
                overlay.renderPylonAura(world, x, y, z, color);
                asked++;
                check(overlay.found == PylonGenerator.instance.getNearestPylonSpawn(world, x, y, z, color), "the nearest one, step " + step);
            }
        }
        check(NearestPylons.enabled && searches.getInt(null) < asked / 2, searches.getInt(null) + " searches for " + asked);
        System.out.println("  " + searches.getInt(null) + " searches for " + asked + " questions");
    }

    private static void pylon(Random random, CrystalElement color, int dimension) {
        Collection<PylonGenerator.PylonEntry> all = PylonGenerator.instance.of(color, null);
        if (all == null) all = PylonGenerator.instance.of(color, new ArrayList<PylonGenerator.PylonEntry>());
        all.add(new PylonGenerator.PylonEntry(new WorldLocation(dimension, random.nextInt(3000) - 1500, 60 + random.nextInt(40),
            random.nextInt(3000) - 1500)));
    }

    // Pillars

    public static void pillars() throws Exception {
        final TileEnderPillar shown = new TileEnderPillar(world(0, true)), real = new TileEnderPillar(world(0, false));
        for (int metadata = 0; metadata < 4; metadata++) {
            shown.metadata = real.metadata = metadata;
            shown.searches = real.searches = 0;
            shown.init = true;
            shown.getNearbyTiles();
            real.getNearbyTiles();
            check(real.searches == 1 && real.init, "the server always searches");
            check(shown.searches == (metadata == 3 ? 1 : 0), "the client searches for a pillar at work: " + metadata);
            check(shown.init == (metadata == 3), "and searches as soon as it starts: " + metadata);
        }
        PillarScans.enabled = false;
        shown.metadata = 0;
        shown.searches = 0;
        shown.getNearbyTiles();
        check(shown.searches == 1, "off");
        PillarScans.enabled = true;
    }

    private static void check(boolean right, String what) {
        if (!right) throw new AssertionError(what);
    }
}
