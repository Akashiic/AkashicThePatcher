import Reika.ChromatiCraft.Block.BlockFakeSky;
import Reika.ChromatiCraft.ChromaticEventManager;
import Reika.ChromatiCraft.Registry.Chromabilities;
import Reika.ChromatiCraft.TileEntity.Acquisition.TileEntityTeleportationPump;
import Reika.DragonAPI.Extras.WorldAccessHooks;
import Reika.DragonAPI.Instantiable.Data.Immutable.DecimalPosition;
import Reika.DragonAPI.Instantiable.Effects.TruncatedCube;
import Reika.DragonAPI.Instantiable.Event.BlockUpdateEvent;
import Reika.DragonAPI.Instantiable.Event.CanSeeSkyEvent;
import Reika.DragonAPI.Instantiable.Event.Client.LightVisualBrightnessEvent;
import Reika.DragonAPI.Libraries.World.ReikaWorldHelper;
import am2.AMEventHandler;
import am2.api.SkillTreeEntry;
import am2.api.spell.component.interfaces.ISkillTreeEntry;
import am2.spell.SkillTreeManager;
import com.akashic.thepatcher.module.framecost.CubeFaces;
import com.akashic.thepatcher.module.threads.QuietTransformer;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataUpdatePropagatorV2;
import com.seibel.distanthorizons.core.generation.queues.LodRequestModule;
import com.seibel.distanthorizons.core.multiplayer.server.FullDataSourceRequestHandler;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.BlockKeys;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import journeymap.client.cartography.color.ColorManager;
import journeymap.client.model.block.BlockMD;
import journeymap.common.chunk.JMChunkCache;
import journeymap.common.chunk.JMChunkSnapshot;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.tclproject.mysteriumlib.asm.fixes.MysteriumPatchesFixesMagicka;
import noppes.npcs.CustomNpcs;
import noppes.npcs.ScriptForgeEventHandler;
import noppes.npcs.controllers.ScriptController;
import noppes.npcs.controllers.data.ForgeDataScript;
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
            for (String test : args.length > 0 ? args : new String[] {"shapes", "pictures", "notes", "skills", "textures", "sky", "light", "blocks", "cubes", "names", "pumps", "tickers"}) {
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
            "Reika.DragonAPI.Instantiable.Event.CanSeeSkyEvent", "Reika.ChromatiCraft.Block.BlockFakeSky$SkyCache",
            "Reika.DragonAPI.Instantiable.Event.Client.LightVisualBrightnessEvent", "Reika.DragonAPI.Extras.WorldAccessHooks",
            "Reika.DragonAPI.Instantiable.Effects.TruncatedCube",
            "Reika.ChromatiCraft.Registry.Chromabilities", "net.tclproject.mysteriumlib.asm.fixes.MysteriumPatchesFixesMagicka",
            "journeymap.client.cartography.color.ColorManager", "journeymap.client.model.block.BlockMD$BlockMDCacheKey",
            "dev.ftb.mods.ftbchunks.client.map.BlockKeys",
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

    public static void sky() {
        final Random random = new Random(71);
        final Chunk[] chunks = new Chunk[6];
        for (int i = 0; i < chunks.length; i++) {
            chunks[i] = new Chunk();
            chunks[i].field_76637_e = new World();
            chunks[i].field_76635_g = random.nextInt(9) - 4;
            chunks[i].field_76647_h = random.nextInt(9) - 4;
            for (int n = 0; n < 256; n++) chunks[i].field_76634_f[n] = random.nextInt(250);
        }
        CanSeeSkyEvent.fire(chunks[0], 0, 0, 0);
        ask(chunks, random, false, "nobody listens");
        CanSeeSkyEvent.LISTENERS.add(3, EventPriority.NORMAL, new ScriptForgeEventHandler(), EventPriority.LOWEST, new ChromaticEventManager());
        BlockFakeSky.keys = 0;
        ask(chunks, random, false, "ChromatiCraft without false sky");
        check(BlockFakeSky.keys == 0, "nothing to look up: " + BlockFakeSky.keys);
        for (Chunk chunk : chunks) {
            for (int n = 0; n < 90; n++) {
                final int y = random.nextInt(250);
                BlockFakeSky.add(chunk.field_76637_e, (chunk.field_76635_g << 4) + random.nextInt(16), random.nextInt(y + 1), y, (chunk.field_76647_h << 4) + random.nextInt(16));
            }
        }
        ask(chunks, random, false, "with false sky");
        scripts(true);
        final int heard = ScriptForgeEventHandler.heard;
        ask(chunks, random, true, "a script of CustomNPC+ hears everything");
        check(ScriptForgeEventHandler.heard - heard == 40000, "the script hears each one");
        scripts(false);
        ask(chunks, random, false, "the scripts are turned off");
        CanSeeSkyEvent.LISTENERS.add(3, event -> {
            if ((((CanSeeSkyEvent) event).y & 1) == 0) event.result = false;
        });
        ask(chunks, random, true, "somebody else listens too");
        CanSeeSkyEvent.LISTENERS.removeLast(3);
        ask(chunks, random, false, "and not any more");
        BlockFakeSky.clearCache();
        BlockFakeSky.keys = 0;
        ask(chunks, random, false, "the false sky is gone");
        check(BlockFakeSky.keys == 0, "nothing to look up again");
    }

    private static void scripts(boolean on) {
        CustomNpcs.server = new MinecraftServer();
        ScriptController.Instance = new ScriptController();
        ScriptController.Instance.forgeScripts = new ForgeDataScript();
        ScriptController.Instance.forgeScripts.enabled = on;
    }

    public static void light() {
        final World world = new World();
        for (int i = 0; i < 16; i++) world.field_73011_w.field_76573_f[i] = i / 20F;
        // The first question makes one event, to find who listens.
        LightVisualBrightnessEvent.fire(world, 0, 0, 0);
        LightVisualBrightnessEvent.fireMixed(0, null, 0, 0, 0, 0, 0);
        lights(world, 0, false, "nobody listens");
        LightVisualBrightnessEvent.LISTENERS.add(3, EventPriority.NORMAL, new ScriptForgeEventHandler());
        LightVisualBrightnessEvent.LightMixedBrightnessEvent.LISTENERS.add(3, EventPriority.NORMAL, new ScriptForgeEventHandler());
        CustomNpcs.server = null;
        lights(world, 0, false, "a player on a server");
        scripts(true);
        lights(world, 2, false, "a script");
        scripts(false);
        lights(world, 0, false, "no script");
        LightVisualBrightnessEvent.LISTENERS.add(3, event -> ((LightVisualBrightnessEvent) event).brightness += 5);
        LightVisualBrightnessEvent.LightMixedBrightnessEvent.LISTENERS.add(3,
            event -> ((LightVisualBrightnessEvent.LightMixedBrightnessEvent) event).value += 5);
        lights(world, 2, true, "somebody changes it");
    }

    /** A block that changes is only told to somebody who wants to know. */
    public static void blocks() {
        final WorldAccessHooks hooks = new WorldAccessHooks(new World());
        hooks.func_147586_a(0, 0, 0);
        BlockUpdateEvent.LISTENERS.add(3, EventPriority.NORMAL, new ScriptForgeEventHandler());
        CustomNpcs.server = null;
        changes(hooks, 0, "a player on a server");
        scripts(false);
        changes(hooks, 0, "no script");
        scripts(true);
        final int heard = ScriptForgeEventHandler.heard;
        changes(hooks, 2000, "a script");
        check(ScriptForgeEventHandler.heard - heard == 2000, "the script hears each one");
        scripts(false);
        final List<String> told = new ArrayList<>();
        BlockUpdateEvent.LISTENERS.add(3, event -> told.add(((BlockUpdateEvent) event).what));
        changes(hooks, 2000, "somebody wants to know");
        check(told.size() == 2000 && told.get(0).equals("0 1 2 false") && told.get(1).equals("0 1 2 true"), "and is told all of it");
        BlockUpdateEvent.LISTENERS.removeLast(3);
        changes(hooks, 0, "until it leaves");
    }

    private static void changes(WorldAccessHooks hooks, int events, String when) {
        final int made = Event.made;
        for (int n = 0; n < 1000; n++) {
            hooks.func_147586_a(n, 1, 2);
            hooks.func_147588_b(n, 1, 2);
        }
        check(Event.made - made == events, when + ": events made " + (Event.made - made));
    }

    private static void lights(World world, int events, boolean more, String when) {
        for (int n = 0; n < 5000; n++) {
            final int made = Event.made, x = n % 71, y = n % 37, z = n % 13;
            final float bright = LightVisualBrightnessEvent.fire(world, x, y, z);
            final int mixed = LightVisualBrightnessEvent.fireMixed(n, null, x, y, z, 3, 4);
            check(Event.made - made == events, when + ": events made " + (Event.made - made));
            check(bright == world.field_73011_w.field_76573_f[world.func_72957_l(x, y, z)] + (more ? 5 : 0), when + ": brightness");
            check(mixed == n + (more ? 5 : 0), when + ": mixed brightness");
        }
    }

    /** Point for point what CubeFaces of beta.68 draws. */
    public static void cubes() {
        final Random random = new Random(72);
        for (int n = 0; n < 400; n++) {
            final double main = random.nextDouble(), cut = random.nextDouble() * main;
            final double x = random.nextGaussian() * 40, y = n == 0 ? 0 : random.nextGaussian() * 40, z = random.nextGaussian() * 40;
            final int faces = random.nextInt(), lines = random.nextInt();
            final float distance = random.nextFloat() * 60;
            final boolean outline = random.nextBoolean();
            final TruncatedCube cube = new TruncatedCube(cut, main);
            Tessellator.drawn.clear();
            CubeFaces.draw(cube, x, y, z, faces, lines, outline, distance);
            final List<String> expected = new ArrayList<>(Tessellator.drawn);
            Tessellator.drawn.clear();
            final int made = DecimalPosition.made;
            cube.render(x, y, z, faces, lines, outline, distance);
            check(expected.equals(Tessellator.drawn), "cube " + n + " is another one");
            check(expected.size() > 100 && GL11.line == 1.5F, "something is drawn, and the width of lines is back");
            check(DecimalPosition.made - made == 0 || n == 0, "no points are made: " + (DecimalPosition.made - made));
        }
        final TruncatedCube own = new TruncatedCube(0.2, 0.5).cache(9, 9, 9);
        Tessellator.drawn.clear();
        own.render(1, 2, 3, 4, 5, false, 6);
        check(Tessellator.drawn.contains("9.5 9.5 9.2"), "a cube with points of its own keeps them");
        CubeFaces.enabled = false;
        Tessellator.drawn.clear();
        new TruncatedCube(0.2, 0.5).render(1, 2, 3, 4, 5, false, 6);
        check(Tessellator.drawn.isEmpty(), "turned off with the switch of beta.68");
        CubeFaces.enabled = true;
    }

    /** What is asked for each machine or column of a map. */
    public static void names() throws Exception {
        final EntityPlayer player = new EntityPlayer();
        int made = NBTTagCompound.made;
        for (int n = 0; n < 100; n++) check(!Chromabilities.enabledOn(player, () -> "a"), "no ability");
        check(!Chromabilities.enabledOn(null, () -> "a") && NBTTagCompound.made == made, "and no tag for it");
        player.getEntityData().put("chromabilities", 7);
        check(!Chromabilities.enabledOn(player, () -> "a"), "something else with that name");
        final NBTTagCompound abilities = new NBTTagCompound();
        abilities.put("a", true);
        player.getEntityData().put("chromabilities", abilities);
        made = NBTTagCompound.made;
        check(Chromabilities.enabledOn(player, () -> "a") && !Chromabilities.enabledOn(player, () -> "b"), "the ability of the player");
        check(NBTTagCompound.made == made, "without a new tag");

        final TileEntity tile = new TileEntity();
        check(!MysteriumPatchesFixesMagicka.hasWorldObj(tile), "no world");
        tile.world = new World();
        for (int n = 0; n < 100; n++) check(MysteriumPatchesFixesMagicka.hasWorldObj(tile), "in a world");
        check(MysteriumPatchesFixesMagicka.texts == 0, "nothing is written: " + MysteriumPatchesFixesMagicka.texts);
        AMEventHandler.slowedTiles.put("0_0_0", 4);
        int ticks = 0;
        for (int n = 0; n < 100; n++) if (MysteriumPatchesFixesMagicka.hasWorldObj(tile)) ticks++;
        check(ticks == 25, "a slowed machine still is: " + ticks);
        AMEventHandler.slowedTiles.clear();
        check(MysteriumPatchesFixesMagicka.hasWorldObj(tile) && MysteriumPatchesFixesMagicka.texts == 100, "until the spell ends");

        final ColorManager colors = new ColorManager();
        final float[] red = {1, 0, 0};
        ColorManager.files.put("red", red);
        for (int n = 0; n < 50; n++) {
            check(colors.getAverageColor(Collections.singletonList("red")) == red, "a color");
            check(colors.getAverageColor(Collections.singletonList("none")) == null, "no color");
        }
        check(colors.searches == 2, "each one is searched once: " + colors.searches);
        ColorManager.files.put("none", red);
        check(colors.getAverageColor(Collections.singletonList("none")) == null, "for a minute");
        colors.packsLoaded();
        check(colors.getAverageColor(Collections.singletonList("none")) == red, "or until the packs are loaded again");

        final Random random = new Random(73);
        for (int n = 0; n < 1000; n++) {
            final Block block = n == 0 ? null : new Block();
            final int meta = random.nextInt();
            check(new BlockMD.BlockMDCacheKey(block, meta).hashCode() == java.util.Arrays.hashCode(new Object[] {block, meta}), "the same number");
        }

        final List<Block> blocks = new ArrayList<>();
        for (int n = 0; n < 40; n++) {
            blocks.add(new Block());
            BlockKeys.registry.put(blocks.get(n), n % 5 == 0 ? "plain" + n : "mod" + n % 3 + ":block" + n);
        }
        final Block unknown = new Block();
        for (int round = 0; round < 3; round++) {
            for (int n = 0; n < 40; n++) {
                for (int meta = -3; meta < 20; meta++) {
                    final String domain = n % 5 == 0 ? "minecraft" : "mod" + n % 3, path = (n % 5 == 0 ? "plain" : "block") + n + "@" + (meta & 15);
                    check(BlockKeys.of(blocks.get(n), meta).equals(new ResourceLocation(domain, path)), "name of a block");
                }
            }
            check(BlockKeys.of(null, 0) == BlockKeys.AIR && BlockKeys.of(unknown, 0) == BlockKeys.AIR, "air");
        }
        check(BlockKeys.asked == 40 * 16 + 3, "each name is made once: " + BlockKeys.asked);
        BlockKeys.registry.put(unknown, "late:block");
        check(BlockKeys.of(unknown, 1).equals(new ResourceLocation("late", "block@1")), "a block without a name can get one later");
    }

    /** The same answer as with the event, and an event only when it is needed. */
    private static void ask(Chunk[] chunks, Random random, boolean events, String when) {
        int yes = 0;
        for (int n = 0; n < 20000; n++) {
            final Chunk chunk = chunks[random.nextInt(chunks.length)];
            final int x = random.nextInt(16), y = random.nextInt(256), z = random.nextInt(16), made = Event.made;
            final boolean answer = CanSeeSkyEvent.fire(chunk, x, y, z);
            check(Event.made - made == (events ? 1 : 0), when + ": events made " + (Event.made - made));
            final CanSeeSkyEvent evt = new CanSeeSkyEvent(chunk, x + (chunk.field_76635_g << 4), y, z + (chunk.field_76647_h << 4));
            final int keys = BlockFakeSky.keys;
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(evt);
            BlockFakeSky.keys = keys;
            check(answer == (evt.result != null ? evt.result : y >= chunk.field_76634_f[z << 4 | x]), when + ": another answer");
            if (answer) yes++;
        }
        check(yes > 1000 && yes < 19000, "both answers happen");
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
    /** Memory in use: the least of a few collections, because one alone can leave garbage of other threads. */
    private static long used() {
        long least = Long.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            System.gc();
            least = Math.min(least, Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
        }
        return least;
    }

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
        int most = 0;
        for (int tick = 0; tick == 0 || loaded[0].fastscan || loaded[1].fastscan || loaded[2].fastscan; tick++) {
            check(tick < 3000, "the search ends");
            final int looks = ocean.looks;
            for (TileEntityTeleportationPump pump : loaded) pump.updateEntity(ocean, 0, 70, 0, 0);
            // Counted, not timed: a busy computer makes a tick longer, but never lets it look at more chunks.
            most = Math.max(most, ocean.looks - looks);
            ocean.time++;
        }
        check(most <= 3, "10 ms are at most three chunks of 4 ms, for all pumps together: " + most);
        final int blocks = (range * 2 + 1) * (range * 2 + 1) * 23;
        for (TileEntityTeleportationPump pump : loaded) check(((List<?>) pump.fluids().get(FluidRegistry.WATER)).size() == blocks, "all of the ocean");
        final long with = used();
        for (TileEntityTeleportationPump pump : loaded) ((List<?>) pump.fluids().get(FluidRegistry.WATER)).clear();
        final long each = (with - used()) / 3;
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
