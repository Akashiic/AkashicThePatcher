import Reika.ChromatiCraft.TileEntity.Acquisition.TileEntityTeleportationPump;
import Reika.DragonAPI.Libraries.World.ReikaWorldHelper;
import am2.api.SkillTreeEntry;
import am2.api.spell.component.interfaces.ISkillTreeEntry;
import am2.spell.SkillTreeManager;
import com.akashic.thepatcher.module.threads.QuietTransformer;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataUpdatePropagatorV2;
import com.seibel.distanthorizons.core.generation.queues.LodRequestModule;
import com.seibel.distanthorizons.core.multiplayer.server.FullDataSourceRequestHandler;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.MapRegionTexture;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import journeymap.common.chunk.JMChunkCache;
import journeymap.common.chunk.JMChunkSnapshot;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import org.lwjgl.opengl.GL11;

/** The changes, applied by the real transformer to fixtures with the calls of the mods. Takes about 20 seconds, nearly all waiting. */
public final class QuietThreadsGate {

    public static void main(String[] args) throws Exception {
        final List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        Launch.classLoader = new LaunchClassLoader(path.toArray(new URL[0]));
        Launch.blackboard = new HashMap<>();
        Launch.classLoader.registerTransformer(QuietTransformer.class.getName());
        Thread.currentThread().setContextClassLoader(Launch.classLoader);
        System.setProperty("akashic.quietThreads.chunkSeconds", "3");
        try {
            final Class<?> gate = Class.forName(QuietThreadsGate.class.getName(), true, Launch.classLoader);
            // With arguments, only those tests.
            for (String test : args.length > 0 ? args : new String[] {"shapes", "pictures", "notes", "skills", "textures", "pumps", "tickers"}) {
                gate.getMethod(test).invoke(null);
                System.out.println(test + " PASS");
            }
            System.out.println("QUIET_THREADS_GATE PASS java " + System.getProperty("java.version"));
        } catch (InvocationTargetException e) {
            e.getCause().printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    public static void shapes() throws Exception {
        final byte[] other;
        try (InputStream in = Launch.classLoader.getResourceAsStream("am2/api/SkillTreeEntry.class")) {
            final java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            for (int one; (one = in.read()) >= 0;) all.write(one);
            other = all.toByteArray();
        }
        final QuietTransformer transformer = new QuietTransformer();
        for (String name : new String[] {"dev.ftb.mods.ftbchunks.client.map.MapRegion", "dev.ftb.mods.ftbchunks.client.map.MapRegionTexture",
            "net.minecraft.client.renderer.texture.TextureUtil", "journeymap.common.chunk.JMChunkCache", "am2.spell.SkillTreeManager",
            "Reika.ChromatiCraft.TileEntity.Acquisition.TileEntityTeleportationPump",
            "com.seibel.distanthorizons.core.generation.queues.LodRequestModule",
            "com.seibel.distanthorizons.core.multiplayer.server.FullDataSourceRequestHandler",
            "com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataUpdatePropagatorV2", "some.other.Type"}) {
            check(transformer.transform(name, name, other) == other, "another shape comes back untouched: " + name);
        }
    }

    public static void pictures() {
        final MapRegion region = new MapRegion();
        final MapRegionTexture picture = region.regionTexture();
        for (int i = 0; i < 50; i++) region.update(true);
        check(region.saves == 50, "every change is still saved");
        check(picture.drawings == 0, "nobody looks, nothing is drawn: " + picture.drawings);
        check(FTBChunksClient.INSTANCE.getMinimapRenderer().asked == 50, "the minimap is told of each change");

        check(picture.getTextureID() == null && picture.drawings == 1, "the first look draws it");
        check(picture.getTextureID() == null && picture.drawings == 1, "and only once");
        picture.finish();
        for (int i = 0; i < 5; i++) check("id".equals(picture.getTextureID()), "ready");
        check(picture.drawings == 1, "without a change it stays: " + picture.drawings);

        region.update(false);
        region.update(false);
        check("id".equals(picture.getTextureID()) && picture.drawings == 2, "a change is drawn on the next look, with the old picture until then");
        region.update(false);
        check("id".equals(picture.getTextureID()) && picture.drawings == 2, "a change in the middle of a drawing");
        picture.finish();
        check(picture.drawings == 3, "is drawn after it");
        picture.finish();
        check(picture.drawings == 3, "and then it rests");

        region.update(false);
        check("drawing 3".equals(picture.bakedTexture()) && picture.drawings == 4, "the minimap looks through the other method");
        picture.finish();
        check("drawing 4".equals(picture.bakedTexture()) && picture.drawings == 4, "and gets the new one");
    }

    public static void notes() throws Exception {
        final JMChunkCache cache = JMChunkCache.INSTANCE;
        cache.close();
        final JMChunkSnapshot[] copies = new JMChunkSnapshot[12];
        final long key = ChunkCoordIntPair.func_77272_a(3, -7);
        for (int i = 0; i < copies.length; i++) {
            cache.put(copies[i] = new JMChunkSnapshot(3, -7));
            check(cache.getMemOnly(key) == copies[i], "the map always has the newest");
        }
        check(cache.written.size() == 1 && cache.written.get(0) == copies[0], "the first at once, the rest wait");
        final JMChunkSnapshot neighbor = new JMChunkSnapshot(4, -7);
        cache.put(neighbor);
        check(cache.written.size() == 2 && cache.written.get(1) == neighbor, "another chunk does not wait");
        final JMChunkSnapshot last = new JMChunkSnapshot(4, -7);
        cache.put(last);
        check(cache.written.size() == 2, "its second copy does");
        cache.invalidate(neighbor.getChunkPos());
        check(cache.written.size() == 3 && cache.written.get(2) == last, "until the game drops the chunk");
        final long since = System.nanoTime();
        while (cache.written.size() < 4 && System.nanoTime() - since < 12_000_000_000L) Thread.sleep(50);
        Thread.sleep(300);
        check(cache.written.size() == 4 && cache.written.contains(copies[11]), "then only the newest of each: " + cache.written.size());
        check(cache.getMemOnly(ChunkCoordIntPair.func_77272_a(4, -7)) == null, "a chunk the game dropped does not stay in memory");
        check(cache.getMemOnly(key) == copies[11], "the other one does");

        // Many threads and few chunks: the newest copy of each is always the one in memory, and in the end the one on the disk.
        cache.close();
        final JMChunkSnapshot[] newest = new JMChunkSnapshot[4];
        final List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < newest.length; i++) {
            final int chunk = i;
            threads.add(start(() -> {
                final long until = System.nanoTime() + 8_000_000_000L, at = ChunkCoordIntPair.func_77272_a(chunk, 0);
                for (int n = 0; System.nanoTime() < until; n++) {
                    cache.put(newest[chunk] = new JMChunkSnapshot(chunk, 0));
                    if (cache.getMemOnly(at) == newest[chunk]) continue;
                    // Only for the moment in which the waiting copy is written.
                    for (int tries = 0; tries < 200 && cache.getMemOnly(at) != newest[chunk]; tries++) {
                        try {
                            Thread.sleep(1);
                        } catch (InterruptedException e) {
                            return;
                        }
                    }
                    if (cache.getMemOnly(at) != newest[chunk]) {
                        newest[chunk] = null;
                        return;
                    }
                }
            }));
        }
        for (Thread thread : threads) thread.join();
        Thread.sleep(6000);
        check(cache.written.size() <= newest.length * 5, "a few writes: " + cache.written.size());
        for (int i = 0; i < newest.length; i++) {
            check(newest[i] != null && cache.getMemOnly(ChunkCoordIntPair.func_77272_a(i, 0)) == newest[i], "the newest in memory");
            JMChunkSnapshot onDisk = null;
            for (JMChunkSnapshot each : cache.written) if (each.getChunkPos().field_77276_a == i) onDisk = each;
            check(onDisk == newest[i], "the newest on the disk");
        }

        cache.put(new JMChunkSnapshot(3, 0));
        cache.close();
        Thread.sleep(6000);
        check(cache.written.isEmpty(), "nothing of the old world is written in the next one");
        cache.put(copies[0]);
        check(cache.written.size() == 1, "which starts again");
    }

    public static void skills() {
        final Random random = new Random(5);
        final SkillTreeManager manager = SkillTreeManager.instance;
        final ISkillTreeEntry[] parts = new ISkillTreeEntry[60];
        for (int i = 0; i < parts.length; i++) parts[i] = new ISkillTreeEntry() {};
        for (int round = 0; round < 300; round++) {
            if (round % 40 == 39) {
                // init: the lists are emptied and filled with new objects, sometimes as many as before.
                for (int tree = 0; tree < 4; tree++) {
                    final int size = manager.real(tree).size();
                    manager.real(tree).clear();
                    for (int i = 0; i < size; i++) manager.real(tree).add(new SkillTreeEntry(parts[random.nextInt(parts.length)]));
                }
            } else {
                manager.real(random.nextInt(4)).add(new SkillTreeEntry(random.nextInt(9) == 0 ? null : parts[random.nextInt(parts.length)]));
            }
            for (ISkillTreeEntry part : parts) {
                final SkillTreeEntry expected = SkillTreeManager.slowly(part);
                final int copies = SkillTreeManager.copies;
                check(manager.getSkillTreeEntry(part) == expected, "the same entry");
                check(SkillTreeManager.copies == copies, "without a copy of the lists");
            }
            check(manager.getSkillTreeEntry(null) == null, "no part, no entry");
        }
    }

    /** The class of the game itself, with a graphics card that keeps what it gets (fixtures/org/lwjgl/opengl/GL11). */
    public static void textures() throws Exception {
        final Method upload = TextureUtil.class.getDeclaredMethod("func_110993_a", BufferedImage.class, int.class, int.class, boolean.class, boolean.class);
        upload.setAccessible(true);
        // Its own first picture goes before the test.
        Class.forName(TextureUtil.class.getName());
        final Random random = new Random(9);
        // The last ones are longer than a stripe of 4,194,304 pixels, or exactly one.
        final int[][] sizes = {{1, 1}, {16, 16}, {64, 32}, {7, 300}, {256, 256}, {1000, 3}, {2048, 2048}, {2048, 2049}, {3000, 3001}};
        for (int[] size : sizes) {
            final BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < size[1]; y++) for (int x = 0; x < size[0]; x++) image.setRGB(x, y, random.nextInt() | 0xFF000000);
            GL11.received = new int[size[0] * size[1]];
            GL11.width = size[0];
            GL11.stripes = 0;
            final com.sun.management.ThreadMXBean memory = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
            final long before = memory.getThreadAllocatedBytes(Thread.currentThread().getId());
            upload.invoke(null, image, 5, 9, false, false);
            final long made = memory.getThreadAllocatedBytes(Thread.currentThread().getId()) - before;
            final int[] expected = image.getRGB(0, 0, size[0], size[1], null, 0, size[0]);
            check(java.util.Arrays.equals(expected, GL11.received), "every pixel arrives in its place: " + size[0] + " x " + size[1]);
            check(GL11.stripes == (size[0] * (long) size[1] + 4194304 / size[0] * size[0] - 1) / (4194304 / size[0] * size[0]), "as many stripes as before");
            check(size[0] * size[1] > 70000 || made < 600000, "without the array of 16 MB: " + made + " bytes for " + size[0] + " x " + size[1]);
        }
    }

    private static final Fluid OIL = new Fluid(), FUEL = new Fluid();

    private static World lake(Random random, int x, int z, int range) {
        final World world = new World();
        final Block stone = new Block(), water = new BlockLiquid();
        final Block[] others = {new ReikaWorldHelper.Pool(OIL, 1000), new ReikaWorldHelper.Pool(OIL, 250), new ReikaWorldHelper.Pool(FUEL, 1000),
            new ReikaWorldHelper.Pool(FUEL, -1), new ReikaWorldHelper.Pool(FUEL, 0)};
        for (int i = x - range - 3; i <= x + range + 3; i++) for (int k = z - range - 3; k <= z + range + 3; k++) for (int y = 0; y < 60; y++) {
            if (y > 34 && y < 50) continue;
            final int kind = random.nextInt(12);
            world.set(i, y, k, kind < 5 ? others[kind] : kind < 8 ? water : stone);
        }
        world.set(x, 255, z, water);
        return world;
    }

    /** Every block that the pump should find, as x, y, z and amount, by a look at each position. */
    private static Set<String> all(World world, int x, int z, int range, Fluid fluid) {
        final Set<String> all = new HashSet<>();
        for (int y = 0; y < 256; y++) for (int i = x - range; i <= x + range; i++) for (int k = z - range; k <= z + range; k++) {
            final Block block = world.func_147439_a(i, y, k);
            if (fluid == FluidRegistry.WATER && block instanceof BlockLiquid) all.add(i + " " + y + " " + k + " 100");
            if (!(block instanceof ReikaWorldHelper.Pool)) continue;
            final ReikaWorldHelper.Pool pool = (ReikaWorldHelper.Pool) block;
            if (pool.fluid == fluid && pool.amount > 0) all.add(i + " " + y + " " + k + " " + pool.amount);
        }
        return all;
    }

    private static int search(TileEntityTeleportationPump pump, World world, int x, int z) {
        int ticks = 0;
        do {
            pump.updateEntity(world, x, 70, z, 0);
            world.time++;
            check(++ticks < 5000, "the search ends");
        } while (pump.scanning || pump.fastscan);
        return ticks;
    }

    private static void drain(TileEntityTeleportationPump pump, World world, int x, int z, Fluid fluid, Set<String> expected) {
        pump.selected = fluid;
        int amount = 0;
        for (String each : expected) amount += Integer.parseInt(each.substring(each.lastIndexOf(' ') + 1));
        check(pump.counts().get(fluid) == amount, "the amount shown: " + pump.counts().get(fluid) + ", " + amount);
        for (int i = expected.size() + 5; i > 0; i--) pump.updateEntity(world, x, 70, z, 0);
        final Set<String> pumped = new HashSet<>();
        int last = 255;
        for (int[] at : pump.pumped) {
            check(at[1] <= last, "from the top down");
            last = at[1];
            check(pumped.add(at[0] + " " + at[1] + " " + at[2] + " " + at[3]), "each block once");
        }
        check(pumped.equals(expected), "every block: " + pumped.size() + " of " + expected.size());
        check(pump.counts().get(fluid) == 0, "and nothing is left");
        pump.pumped.clear();
    }

    @SuppressWarnings("unchecked")
    public static void pumps() {
        final Random random = new Random(11);
        for (int[] at : new int[][] {{0, 0, 20}, {-37, 1000, 9}, {123456, -98765, 24}}) {
            final World world = lake(random, at[0], at[1], at[2]);
            final Map<Fluid, Set<String>> expected = new HashMap<>();
            for (Fluid fluid : new Fluid[] {FluidRegistry.WATER, OIL, FUEL}) expected.put(fluid, all(world, at[0], at[1], at[2], fluid));

            // A new pump; the other range before it is what an upgrade beside it does, in the middle of the search.
            final TileEntityTeleportationPump pump = new TileEntityTeleportationPump();
            pump.range = 30;
            pump.updateEntity(world, at[0], 70, at[1], 0);
            pump.range(at[2]);
            world.asked.clear();
            int height = 0;
            world.time++;
            while (pump.scanning) {
                check(pump.height() >= height && pump.height() < 256, "the height goes up");
                height = pump.height();
                pump.updateEntity(world, at[0], 70, at[1], 0);
                world.time++;
            }
            check(pump.height() == 256, "to the end");
            for (int times : world.asked.values()) check(times == 1, "each chunk is asked for once");
            for (Map.Entry<Fluid, Set<String>> each : expected.entrySet()) {
                // Pumping empties the world, so it is filled again for the next pump.
                if (each.getKey() != OIL) drain(pump, world, at[0], at[1], each.getKey(), each.getValue());
            }

            // The addon: sources that are gone are dropped, during the search too, and the lists of two liquids are joined.
            final TileEntityTeleportationPump joined = new TileEntityTeleportationPump();
            joined.range = at[2];
            joined.scanning = false;
            joined.selected = FUEL;
            final World second = lake(new Random(at[2]), at[0], at[1], at[2]);
            final Set<String> both = all(second, at[0], at[1], at[2], OIL);
            both.addAll(all(second, at[0], at[1], at[2], FUEL));
            final Map<Object, Object> lists = (Map<Object, Object>) joined.fluids();
            check(((List<Object>) lists.get(FUEL)).isEmpty() && lists.isEmpty(), "an empty list for a liquid not found yet, and still nothing in the pump");
            final Set<String> found = new HashSet<>();
            for (int tick = 0; tick < 5000 && (joined.age == 0 || joined.fastscan || !lists.isEmpty()); tick++) {
                final List<Object> to = (List<Object>) lists.get(FUEL), from = (List<Object>) lists.get(OIL);
                if (!from.isEmpty()) {
                    if (random.nextBoolean()) from.get(0);
                    to.addAll(from);
                    from.clear();
                }
                for (int n = 0; n < 64 && !to.isEmpty(); n++) {
                    final Object source = to.get(0);
                    check(source == to.get(0), "the first source stays the first");
                    check(n % 16 != 0 || to.size() > 3000 || to.toArray().length == to.size() && to.toArray()[0] == source, "the whole list");
                    check(to.remove(0) == source, "until it is removed");
                    final int[] place = TileEntityTeleportationPump.place(source);
                    check(found.add(place[0] + " " + place[1] + " " + place[2] + " " + place[3]), "each source once");
                }
                joined.selected = null;
                joined.updateEntity(second, at[0], 70, at[1], 0);
                second.time++;
            }
            check(found.equals(both), "the sources of both: " + found.size() + " of " + both.size());
        }

        // Loaded beside an ocean where a chunk takes 4 ms: the game never waits long, and the list is small.
        final World ocean = new World();
        final Block water = new BlockLiquid();
        final int range = 128;
        for (int x = -range; x <= range; x++) for (int z = -range; z <= range; z++) for (int y = 40; y < 63; y++) ocean.set(x, y, z, water);
        ocean.waitNanos = 4_000_000;
        final TileEntityTeleportationPump[] loaded = new TileEntityTeleportationPump[3];
        for (int i = 0; i < loaded.length; i++) {
            loaded[i] = new TileEntityTeleportationPump();
            loaded[i].range = range;
            loaded[i].scanning = false;
        }
        long longest = 0;
        for (int tick = 0; tick == 0 || loaded[0].fastscan || loaded[1].fastscan || loaded[2].fastscan; tick++) {
            check(tick < 3000, "the search ends");
            final long since = System.nanoTime();
            for (TileEntityTeleportationPump pump : loaded) pump.updateEntity(ocean, 0, 70, 0, 0);
            // The first ticks run before Java has compiled the code.
            if (tick > 40) longest = Math.max(longest, System.nanoTime() - since);
            ocean.time++;
        }
        check(longest < 45_000_000, "10 ms and the last chunk, for all pumps together: " + longest / 1000000 + " ms");
        final int blocks = (range * 2 + 1) * (range * 2 + 1) * 23;
        for (TileEntityTeleportationPump pump : loaded) check(((List<?>) pump.fluids().get(FluidRegistry.WATER)).size() == blocks, "all of the ocean");
        System.gc();
        final long with = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        for (TileEntityTeleportationPump pump : loaded) ((List<?>) pump.fluids().get(FluidRegistry.WATER)).clear();
        System.gc();
        final long each = (with - Runtime.getRuntime().totalMemory() + Runtime.getRuntime().freeMemory()) / 3;
        check(each < blocks * 8L, "at most 8 bytes for each block, not 80: " + each * 10 / blocks / 10.0);
    }

    private static Thread start(final Runnable work) {
        final Thread thread = new Thread(work);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    public static void tickers() throws Exception {
        final LodRequestModule idle = new LodRequestModule(), generating = new LodRequestModule();
        generating.lodRequestStateRef.set("state");
        final FullDataSourceRequestHandler quiet = new FullDataSourceRequestHandler(), asked = new FullDataSourceRequestHandler();
        asked.pendingRequests.put(1L, "request");
        final FullDataUpdatePropagatorV2 empty = new FullDataUpdatePropagatorV2(), full = new FullDataUpdatePropagatorV2();
        full.full = true;
        final List<Thread> threads = new ArrayList<>();
        threads.add(start(idle::run));
        threads.add(start(generating::run));
        threads.add(start(quiet::run));
        threads.add(start(asked::run));
        threads.add(start(empty::run));
        threads.add(start(full::run));

        Thread.sleep(3000);
        check(quiet.ticks > 90, "five seconds at the old pace: " + quiet.ticks);
        Thread.sleep(3500);
        final int[] before = {idle.ticks, generating.ticks, quiet.ticks, asked.ticks, empty.rounds, full.rounds};
        Thread.sleep(4000);
        final int[] now = {idle.ticks, generating.ticks, quiet.ticks, asked.ticks, empty.rounds, full.rounds};
        for (int i = 0; i < now.length; i++) now[i] -= before[i];
        final String seen = java.util.Arrays.toString(now);
        check(now[0] >= 10 && now[0] <= 21 && now[2] >= 10 && now[2] <= 21, "5 times a second with nothing to do: " + seen);
        check(now[1] > 120 && now[3] > 120, "50 times a second with something: " + seen);
        check(now[4] >= 1 && now[4] <= 3, "every 2 seconds when the answers are empty: " + seen);
        check(now[5] >= 13, "4 times a second while the workers are full: " + seen);

        // Work comes: at once at the old pace.
        quiet.requestGroupsByPos.put(1L, "group");
        idle.lodRequestStateRef.set("state");
        empty.repo.waiting = 8;
        Thread.sleep(2100);
        final int[] start = {idle.ticks, quiet.ticks, empty.rounds};
        Thread.sleep(1000);
        check(idle.ticks - start[0] > 30 && quiet.ticks - start[1] > 30, "back to 50 times a second");
        check(empty.rounds - start[2] >= 2, "back to 4 times a second: " + (empty.rounds - start[2]));
        for (Thread thread : threads) thread.interrupt();
        for (Thread thread : threads) thread.join(1000);
        for (Thread thread : threads) check(!thread.isAlive(), "an interruption still ends it");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
