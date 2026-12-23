import Reika.DragonAPI.Instantiable.Effects.TruncatedCube;
import Reika.DragonAPI.Instantiable.Event.Client.EntityRenderEvent;
import Reika.DragonAPI.Instantiable.Event.Client.TileEntityRenderEvent;
import Reika.DragonAPI.Libraries.IO.ReikaTextureHelper;
import airburn.am2playground.event.forge.PGCommonEventHandler;
import airburn.am2playground.preloader.IndependentCompatibilityTransform;
import airburn.am2playground.utils.helpers.PGContingencyTypesHelper;
import am2.AMEventHandler;
import am2.buffs.BuffStatModifiers;
import codechicken.lib.vec.Vector3;
import com.akashic.thepatcher.module.framecost.CubeFaces;
import com.akashic.thepatcher.module.framecost.EventLanes;
import com.akashic.thepatcher.module.framecost.FrameCostTransformer;
import com.akashic.thepatcher.module.framecost.FrameCosts;
import com.akashic.thepatcher.module.framecost.HerdChecks;
import com.akashic.thepatcher.module.framecost.LightMarks;
import com.akashic.thepatcher.module.framecost.MagnetScan;
import com.akashic.thepatcher.module.framecost.MinimapBatch;
import com.akashic.thepatcher.module.framecost.MirrorFrame;
import com.akashic.thepatcher.module.framecost.ModelPart;
import com.akashic.thepatcher.module.framecost.PartList;
import com.akashic.thepatcher.module.framecost.PipeContents;
import com.akashic.thepatcher.module.framecost.RendererBatches;
import com.akashic.thepatcher.module.framecost.SoundReads;
import com.akashic.thepatcher.module.framecost.ThreadPriorities;
import com.akashic.thepatcher.module.framecost.VertexWriters;
import com.denfop.tiles.mechanism.TileEntityMagnet;
import com.gildedgames.the_aether.player.PlayerAether;
import com.gtnewhorizon.gtnhlib.bytebuf.MemoryUtilities;
import com.gtnewhorizon.gtnhlib.client.renderer.TessellatorManager;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.DefaultVertexFormat;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.VertexFormat;
import com.gtnewhorizons.angelica.api.tesr.TesrMeshCache;
import com.gtnewhorizons.angelica.config.AngelicaConfig;
import com.gtnewhorizons.angelica.glsm.DisplayListManager;
import com.gtnewhorizons.angelica.rendering.tesr.BatchEligibility;
import com.gtnewhorizons.angelica.rendering.tesr.ModelPartBatcher;
import com.gtnewhorizons.angelica.rendering.tesr.TesrBatchRenderer;
import com.gtnewhorizons.angelica.rendering.tesr.TesrProviderDispatch;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventBus;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.IEventExceptionHandler;
import cpw.mods.fml.common.eventhandler.IEventListener;
import cpw.mods.fml.common.eventhandler.ListenerList;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import fossilsarcheology.server.entity.EntityFishBase;
import fossilsarcheology.server.entity.EntityPrehistoric;
import fossilsarcheology.server.entity.mob.EntityNautilus;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import journeymap.client.render.backend.mc17.Mc17RenderContext;
import journeymap.client.render.draw.DrawEntityStep;
import journeymap.client.render.draw.DrawStep;
import journeymap.client.ui.minimap.MiniMap;
import journeymap.common.util.LoadedChunksToPoints;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.RenderPartTransmitter;
import mekanism.client.render.tileentity.RenderLaserAmplifier;
import mekanism.common.multipart.PartUniversalCable;
import micdoodle8.mods.galacticraft.core.tick.TickHandlerClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.client.model.obj.Face;
import net.minecraftforge.client.model.obj.GroupObject;
import net.minecraftforge.client.model.obj.TextureCoordinate;
import net.minecraftforge.client.model.obj.Vertex;
import net.minecraftforge.common.util.ForgeDirection;
import org.blockartistry.mod.DynSurround.client.sound.cache.SoundCache;
import org.embeddedt.archaicfix.lighting.world.lighting.LightingEngine;
import org.lwjgl.opengl.GL11;
import sun.misc.Unsafe;
import witchinggadgets.client.render.TileRenderWallMirror;
import witchinggadgets.common.blocks.tiles.TileEntityWallMirror;

/**
 * Loads the real EventBus (Forge 1614) and VertexFormat (GTNHLib 0.11.54), and classes with the shapes of the other ones
 * (test/fixtures), through FrameCostTransformer under -Xverify:all. Each edited class must do what the original did.
 *
 *   FrameCostGate
 */
public final class FrameCostGate {

    public static void main(String[] args) throws Exception {
        final List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        Launch.classLoader = new LaunchClassLoader(path.toArray(new URL[0]));
        Launch.blackboard = new HashMap<>();
        Launch.classLoader.registerTransformer(FrameCostTransformer.class.getName());
        Thread.currentThread().setContextClassLoader(Launch.classLoader);
        try {
            Class.forName(FrameCostGate.class.getName(), true, Launch.classLoader).getMethod("gates").invoke(null);
        } catch (InvocationTargetException e) {
            e.getCause().printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    public static void gates() throws Exception {
        for (String name : new String[] {"cpw.mods.fml.common.eventhandler.EventBus", "journeymap.client.ui.minimap.MiniMap"}) {
            final FrameCostTransformer transformer = new FrameCostTransformer();
            final byte[] other = Launch.classLoader.getClassBytes("am2.buffs.BuffStatModifiers");
            check(transformer.transform(name, name, other) == other, "another shape comes back untouched: " + name);
        }
        events();
        hotEvents();
        vertices();
        minimap();
        light();
        parts();
        mirror();
        lookups();
        buffs();
        fish();
        magnets();
        sounds();
        dinosaurs();
        renderers();
        cubes();
        outline();
        contents();
        priorities();
        System.out.println("FRAME_COST_GATE PASS java " + System.getProperty("java.version"));
    }

    // ---- Events: the same calls, in the same order and phase, with the same cancelling, result and exceptions

    private static final List<String> LOG = new ArrayList<>();
    private static Random actions;

    public static class Common extends Event {
        static final ListenerList LIST = new ListenerList();

        @Override
        public ListenerList getListenerList() {
            return LIST;
        }
    }

    public static class Stoppable extends Common {
        @Override
        public boolean isCancelable() {
            return true;
        }
    }

    public static class Handlers {
        final int id;

        public Handlers(int id) {
            this.id = id;
        }

        void ran(String method, Common event) {
            LOG.add(id + method + event.getPhase() + (event.isCancelable() && event.isCanceled()));
            final int action = actions.nextInt(40);
            if (event.isCancelable() && action < 6) event.setCanceled(action < 4);
            if (action == 39) throw new IllegalStateException(id + method);
            if (action == 38) throw new StackOverflowError(id + method);
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST) public void a(Common e) { ran("a", e); }
        @SubscribeEvent(priority = EventPriority.HIGH, receiveCanceled = true) public void b(Common e) { ran("b", e); }
        @SubscribeEvent public void c(Common e) { ran("c", e); }
        @SubscribeEvent(receiveCanceled = true) public void d(Common e) { ran("d", e); }
        @SubscribeEvent(priority = EventPriority.LOW) public long e(Common e) { ran("e", e); return 1; }
        @SubscribeEvent(priority = EventPriority.LOWEST) public int f(Common e) { ran("f", e); return 1; }
    }

    private static EventBus bus(Random random, int handlers, String[] error) throws Exception {
        final EventBus bus = new EventBus(new IEventExceptionHandler() {
            @Override
            public void handleException(EventBus bus, Event event, IEventListener[] listeners, int index, Throwable thrown) {
                error[0] = index + " " + thrown;
            }
        });
        Method register = null;
        for (Method method : EventBus.class.getDeclaredMethods()) {
            if (method.getName().equals("register") && method.getParameterTypes().length == 4) register = method;
        }
        register.setAccessible(true);
        for (int i = 0; i < handlers; i++) {
            final Method method = Handlers.class.getMethod(String.valueOf((char) ('a' + random.nextInt(6))), Common.class);
            register.invoke(bus, Common.class, new Handlers(i), method, null);
        }
        return bus;
    }

    private static String run(Common event, long seed, String[] error, java.util.concurrent.Callable<?> post) throws Exception {
        LOG.clear();
        error[0] = null;
        actions = new Random(seed);
        String thrown = "";
        Object result = null;
        try {
            result = post.call();
        } catch (IllegalStateException | StackOverflowError e) {
            thrown = e.toString();
        }
        return LOG + " " + result + " " + thrown + " " + error[0] + " " + (event.isCancelable() && event.isCanceled()) + event.getPhase();
    }

    private static int id(EventBus bus) throws Exception {
        final Field id = EventBus.class.getDeclaredField("busID");
        id.setAccessible(true);
        return id.getInt(bus);
    }

    private static void events() throws Exception {
        final Method compile = EventLanes.class.getDeclaredMethod("compile", IEventListener[].class);
        compile.setAccessible(true);
        final Random random = new Random(68);
        final String[] error = new String[1];
        int posts = 0, failures = 0;
        for (int round = 0; round < 120; round++) {
            final EventBus bus = bus(random, 1 + random.nextInt(round % 10 == 0 ? 150 : 12), error);
            final IEventListener[] listeners = Common.LIST.getListeners(id(bus));
            final EventLanes.Lane lane = (EventLanes.Lane) compile.invoke(null, (Object) listeners);
            for (int k = 0; k < 40; k++) {
                final long seed = random.nextLong();
                final Common before = k % 2 == 0 ? new Common() : new Stoppable();
                final Common after = k % 2 == 0 ? new Common() : new Stoppable();
                EventLanes.enabled = false;
                final String original = run(before, seed, error, () -> bus.post(before));
                EventLanes.enabled = true;
                final String compiled = run(after, seed, error, () -> {
                    lane.run(after, bus, listeners);
                    return after.isCancelable() && after.isCanceled();
                });
                check(original.equals(compiled), "event\n" + original + "\n" + compiled);
                posts++;
                if (error[0] != null) failures++;
            }
        }
        check(failures > 100, "exceptions covered: " + failures);
        System.out.println("EVENTS PASS posts=" + posts + " exceptions=" + failures);
    }

    public static class Counter {
        static int lane, loop;

        @SubscribeEvent public void a(Common e) { count(); }
        @SubscribeEvent public void b(Common e) {}
        @SubscribeEvent(priority = EventPriority.LOW) public void c(Common e) {}

        private static void count() {
            for (StackTraceElement frame : new Throwable().getStackTrace()) {
                if (frame.getClassName().contains("framecost.Lane_")) {
                    lane++;
                    return;
                }
            }
            loop++;
        }
    }

    /** EventBus.post goes to the compiled class once the list is hot, and leaves it when a handler is added. */
    private static void hotEvents() throws Exception {
        final EventBus bus = bus(new Random(1), 0, new String[1]);
        Method register = null;
        for (Method method : EventBus.class.getDeclaredMethods()) {
            if (method.getName().equals("register") && method.getParameterTypes().length == 4) register = method;
        }
        register.setAccessible(true);
        for (String name : new String[] {"a", "b", "c"}) {
            register.invoke(bus, Common.class, new Counter(), Counter.class.getMethod(name, Common.class), null);
        }
        final long end = System.nanoTime() + 20000000000L;
        while (Counter.lane == 0 && System.nanoTime() < end) bus.post(new Common());
        check(Counter.loop > 0 && Counter.lane > 0, "hot list compiled");
        register.invoke(bus, Common.class, new Counter(), Counter.class.getMethod("a", Common.class), null);
        final int lane = Counter.lane, loop = Counter.loop;
        bus.post(new Common());
        check(Counter.lane == lane && Counter.loop == loop + 2, "a new handler is called at once");
        EventLanes.Pause.set(true);
        bus.post(new Common());
        check(Counter.lane == lane, "paused");
        EventLanes.Pause.set(false);
        System.out.println("HOT_EVENTS PASS");
    }

    // ---- Vertices: the same bytes as GTNHLib's own loop

    private static void vertices() throws Exception {
        final Method write = VertexFormat.class.getDeclaredMethod("writeToBuffer0", long.class, int[].class, int.class);
        write.setAccessible(true);
        final Random random = new Random(68);
        final long memory = MemoryUtilities.nmemAlloc(1 << 16);
        int formats = 0, copied = 0;
        for (Field field : DefaultVertexFormat.class.getFields()) {
            if (field.getType() != VertexFormat.class) continue;
            final VertexFormat format = (VertexFormat) field.get(null);
            formats++;
            for (int round = 0; round < 60; round++) {
                final int[] data = random.ints(8 * (1 + random.nextInt(200)) + 64).toArray();
                final int size = round < 50 ? data.length - 64 : data.length - 64 - random.nextInt(8);
                VertexWriters.enabled = false;
                final int[][] result = new int[2][];
                final long[] end = new long[2];
                for (int k = 0; k < 2; k++) {
                    for (int i = 0; i < 1 << 14; i++) MemoryUtilities.memPutInt(memory + i * 4L, 0);
                    end[k] = (Long) write.invoke(format, memory, data, size);
                    result[k] = new int[1 << 14];
                    for (int i = 0; i < 1 << 14; i++) result[k][i] = MemoryUtilities.memGetInt(memory + i * 4L);
                    VertexWriters.enabled = true;
                }
                check(end[0] == end[1] && Arrays.equals(result[0], result[1]), "vertices of " + field.getName());
            }
            if (VertexWriters.write(format, memory, new int[16], 16) != 0) copied++;
        }
        check(formats >= 5 && copied >= 4, "formats " + formats + ", with the short copy " + copied);
        System.out.println("VERTICES PASS formats=" + formats + " short=" + copied);
    }

    // ---- Minimap: the same squares, at the same height and in the same order, in fewer draws

    private static void minimap() {
        final Random random = new Random(68);
        int before = 0, after = 0;
        for (int round = 0; round < 200; round++) {
            final MiniMap map = new MiniMap();
            map.steps = new ArrayList<DrawStep>();
            for (int i = random.nextInt(40); i >= 0; i--) {
                final DrawEntityStep step = new DrawEntityStep();
                step.icon = 1 + random.nextInt(5) + (random.nextInt(4) == 0 ? 256 : 0);
                step.ring = 100 + random.nextInt(2) * 2;
                step.dots = round % 3 == 0;
                step.arrow = random.nextInt(3) == 0;
                map.steps.add(step);
            }
            final Mc17RenderContext[] drawn = new Mc17RenderContext[2];
            for (int k = 0; k < 2; k++) {
                MinimapBatch.enabled = k == 1;
                map.drawOnMapEntities(drawn[k] = new Mc17RenderContext(), 0);
                check(drawn[k].settled(), "matrix and layers closed");
            }
            check(drawn[0].squares.equals(drawn[1].squares), "squares\n" + drawn[0].squares + "\n" + drawn[1].squares);
            before += drawn[0].draws;
            after += drawn[1].draws;
        }
        check(after * 4 < before * 3, "draws " + before + " to " + after);
        System.out.println("MINIMAP PASS draws " + before + " -> " + after);
    }

    // ---- Light: the renderer is asked for the same sections, everyone else hears of every block

    /** Another kind of listener, such as JourneyMap's. */
    public static class Listener extends RenderGlobal {
        final List<String> heard = new ArrayList<>();

        @Override
        public void func_147588_b(int x, int y, int z) {
            heard.add(x + " " + y + " " + z);
        }
    }

    private static void light() throws Exception {
        final Random random = new Random(68);
        final String thread = Thread.currentThread().getName();
        int before = 0, after = 0;
        for (int round = 0; round < 100; round++) {
            // The first rounds run off the client thread, where nothing may change.
            Thread.currentThread().setName(round < 10 ? "other" : "Client thread");
            final int[] blocks = new int[3 * (1 + random.nextInt(3000))];
            final int spread = 1 + random.nextInt(200);
            for (int i = 0; i < blocks.length; i++) blocks[i] = random.nextInt(spread) - (i % 3 == 1 ? 0 : spread / 2);
            final RenderGlobal[] render = new RenderGlobal[2];
            final Listener[] others = new Listener[2];
            for (int k = 0; k < 2; k++) {
                final World world = world(true);
                render[k] = new RenderGlobal();
                others[k] = new Listener();
                final Field listeners = World.class.getDeclaredField("field_73021_x");
                unsafe().putObject(world, unsafe().objectFieldOffset(listeners), new ArrayList<Object>(Arrays.asList(render[k], others[k])));
                LightMarks.enabled = k == 1;
                new LightingEngine(world).run(blocks);
                new LightingEngine(world).run(blocks);
            }
            check(others[0].heard.equals(others[1].heard), "other listeners hear of every block");
            check(render[0].sections.equals(render[1].sections), "sections of the renderer");
            check(round >= 10 || render[0].asked == render[1].asked, "only on the client thread");
            before += render[0].asked;
            after += render[1].asked;
        }
        Thread.currentThread().setName(thread);
        check(after * 2 < before, "asked " + before + " to " + after);
        System.out.println("LIGHT PASS asked " + before + " -> " + after);
    }

    // ---- Sounds: the game's thread reads no file, except the silence the mod keeps for errors

    private static void sounds() {
        check(SoundCache.SILENCE != null && SoundCache.read.size() == 1, "silence in memory");
        final ResourceLocation rain = new ResourceLocation("minecraft:sounds/ambient/weather/rain1.ogg");
        check("opened when it plays".equals(SoundCache.getURLForSoundResource(rain)), "opened later");
        SoundReads.enabled = false;
        check(SoundCache.getURLForSoundResource(new ResourceLocation("minecraft:sounds/dig/sand1.ogg")) instanceof byte[], "as before");
        SoundReads.enabled = true;
        check(SoundCache.read.size() == 2, "no other read");
        System.out.println("SOUNDS PASS");
    }

    // ---- Dinosaurs: the same moods, one search a minute, and one place in the flock

    private static void dinosaurs() {
        final EntityPrehistoric[] was = herd(), now = herd();
        final Random random = new Random(68);
        for (int tick = 1; tick <= 12000; tick++) {
            final boolean plants = random.nextBoolean(), crowded = random.nextBoolean();
            for (int k = 0; k < 2; k++) {
                HerdChecks.enabled = k == 1;
                for (EntityPrehistoric dinosaur : k == 1 ? now : was) {
                    dinosaur.field_70173_aa = tick;
                    dinosaur.plants = plants;
                    dinosaur.crowded = crowded;
                    dinosaur.func_70636_d();
                }
            }
            check(was[1].mood == now[1].mood && was[1].mood_noplants == now[1].mood_noplants && was[1].mood_nospace == now[1].mood_nospace,
                "mood at tick " + tick);
        }
        check(now[1].looked == was[1].looked / 1200, "searches " + now[1].looked);
        check(was[0].flockMembers.size() == 24000 && now[0].flockMembers.size() == 2, "flock " + now[0].flockMembers.size());
        System.out.println("DINOSAURS PASS searches " + was[1].looked + " -> " + now[1].looked);
    }

    private static EntityPrehistoric[] herd() {
        final EntityPrehistoric[] herd = { new EntityPrehistoric(), new EntityPrehistoric(), new EntityPrehistoric() };
        herd[1].leader = herd[2].leader = herd[0];
        return herd;
    }

    // ---- DragonAPI's events: the renderer runs once, with the same values, inside what Angelica does around it

    private static void renderers() throws Exception {
        final List<String> log = BatchEligibility.log;
        final boolean[] fail = new boolean[1];
        final TileEntitySpecialRenderer tiles = new TileEntitySpecialRenderer() {
            @Override
            public void func_147500_a(TileEntity tile, double x, double y, double z, float partialTicks) {
                log.add("draw " + x + " " + y + " " + z + " " + partialTicks);
                if (fail[0]) throw new IllegalStateException();
            }
        };
        final Render entities = new Render() {
            @Override
            public void func_76986_a(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
                log.add("draw " + x + " " + y + " " + z + " " + yaw + " " + partialTicks);
                if (fail[0]) throw new IllegalStateException();
            }
        };
        final Runnable tile = () -> TileEntityRenderEvent.fire(tiles, null, 1, 2, 3, 0.5f);
        final Runnable entity = () -> EntityRenderEvent.fire(entities, null, 1, 2, 3, 90, 0.5f);
        BatchEligibility.verdict = 1;
        order(tile, "scope", "provider", "begin 0", "draw 1.0 2.0 3.0 0.5", "end 0", "change 1", "/scope");
        order(tile, "scope", "provider", "begin 1", "draw 1.0 2.0 3.0 0.5", "end 1", "/scope");
        order(entity, "begin 0", "draw 1.0 2.0 3.0 90.0 0.5", "end 0", "change 1");
        BatchEligibility.verdict = 2;
        AngelicaConfig.replay = true;
        order(entity, "record 1", "begin 1", "draw 1.0 2.0 3.0 90.0 0.5", "end 1", "change 2", "/record true 2");
        fail[0] = true;
        order(entity, "record 2", "begin 2", "draw 1.0 2.0 3.0 90.0 0.5", "end 2", "/record false 2", "thrown");
        order(tile, "scope", "provider", "begin 1", "draw 1.0 2.0 3.0 0.5", "end 1", "change 2", "/scope", "thrown");
        fail[0] = false;
        TesrProviderDispatch.provided = true;
        order(tile, "scope", "provider", "/scope");
        TesrProviderDispatch.provided = AngelicaConfig.enableTESRProviderDispatch = AngelicaConfig.enableEntityBatching = false;
        order(tile, "scope", "draw 1.0 2.0 3.0 0.5", "/scope");
        AngelicaConfig.enableTESRProviderDispatch = AngelicaConfig.enableEntityBatching = true;
        RendererBatches.enabled = false;
        order(tile, "draw 1.0 2.0 3.0 0.5");
        order(entity, "draw 1.0 2.0 3.0 90.0 0.5");
        RendererBatches.enabled = true;
        // One that looks different in a group is denied before it draws.
        final TileEntitySpecialRenderer hole = new RenderLaserAmplifier();
        BatchEligibility.verdict = 2;
        order(() -> TileEntityRenderEvent.fire(hole, null, 1, 2, 3, 0.5f), "scope", "provider", "begin 2", "end 2", "/scope");
        // A part keeps the scale of its display list, and gets a new mesh when the list is compiled again.
        final ModelRenderer part = new ModelRenderer(new ModelBase() {});
        final ModelPartBatcher parts = new ModelPartBatcher();
        check(part instanceof PartList, "ModelRenderer without PartList");
        part(parts, part, 0.0625f, 0.0625f, 1);
        compile(part, 0.0625f);
        part(parts, part, 0.0625f, 0.0625f, 2);
        part(parts, part, 1, 0.0625f, 2);
        part(parts, part, 0.0625f, 0.0625f, 2);
        compile(part, 0.0625f);
        part(parts, part, 1, 0.0625f, 3);
        compile(part, 1);
        part(parts, part, 0.0625f, 1, 4);
        names();
        System.out.println("RENDERERS PASS");
    }

    /** A texture DragonAPI binds has one name, and the texture manager finds the same texture by it. */
    private static void names() throws Exception {
        final TextureManager textures = Minecraft.func_71410_x().func_110434_K();
        final ResourceLocation[] names = new ResourceLocation[3];
        final int[] numbers = {7, 5000, 7};
        for (int i = 0; i < numbers.length; i++) {
            final int number = numbers[i];
            for (Method bind : ReikaTextureHelper.class.getDeclaredMethods()) {
                if (bind.isSynthetic()) continue;
                ModelPartBatcher.name = null;
                try {
                    bind.invoke(null, number);
                } catch (InvocationTargetException noGraphics) {
                    check(!(noGraphics.getCause() instanceof VerifyError), "bind " + noGraphics.getCause());
                }
                check(ModelPartBatcher.texture == number && ModelPartBatcher.name != null, bind + " without a name");
                check(textures.func_110581_b(ModelPartBatcher.name).func_110552_b() == number, "another texture");
                names[i] = ModelPartBatcher.name;
            }
        }
        check(names[0] == names[2] && !names[0].equals(names[1]), "names " + Arrays.toString(names));
    }

    private static void part(ModelPartBatcher parts, ModelRenderer part, float asked, float drawn, int built) {
        parts.partDraw(part, asked);
        check(parts.drawn == drawn && parts.built == built, asked + " drawn at " + parts.drawn + ", meshes " + parts.built);
    }

    /** The game's own method; there is no OpenGL here, so it stops where the list would begin. */
    private static void compile(ModelRenderer part, float scale) {
        try {
            final Method compile = ModelRenderer.class.getDeclaredMethod("func_78788_d", float.class);
            compile.setAccessible(true);
            compile.invoke(part, scale);
        } catch (java.lang.reflect.InvocationTargetException noGraphics) {
            check(!(noGraphics.getCause() instanceof VerifyError), "compile " + noGraphics.getCause());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void order(Runnable render, String... expected) {
        BatchEligibility.log.clear();
        try {
            render.run();
        } catch (IllegalStateException e) {
            BatchEligibility.log.add("thrown");
        }
        check(BatchEligibility.log.equals(Arrays.asList(expected)), BatchEligibility.log.toString());
    }

    // ---- Fixed models: the same vertices with the same colors, in fewer draws

    private static String drawn() {
        final StringBuilder text = new StringBuilder();
        for (double[] at : GL11.drawn) {
            for (int i = 0; i < 5; i++) text.append((float) at[i]).append(' ');
            // A vertex keeps its color in 8 bits.
            for (int i = 5; i < 8; i++) text.append(Math.round(at[i] * 255)).append(' ');
        }
        GL11.drawn.clear();
        GL11.draws = 0;
        return text.toString();
    }

    private static void parts() {
        final Random random = new Random(68);
        final GroupObject group = new GroupObject();
        for (int i = 0; i < 40; i++) {
            final Face face = new Face();
            face.vertices = new Vertex[4];
            face.textureCoordinates = new TextureCoordinate[4];
            for (int k = 0; k < 4; k++) {
                face.vertices[k] = new Vertex(random.nextFloat(), random.nextFloat(), random.nextFloat());
                face.textureCoordinates[k] = new TextureCoordinate(random.nextFloat(), random.nextFloat());
            }
            group.faces.add(face);
        }
        final Tessellator game = Tessellator.field_78398_a;
        int buffers = 0;
        for (int round = 0; round < 300; round++) {
            // The changes a mod can make, one at a time: an icon for the texture, a face less, a new color, a moved Tessellator.
            final boolean icon = round == 50 || round == 90, less = round == 120, moved = round % 7 == 3;
            if (icon) {
                for (Face face : group.faces) {
                    for (int k = 0; k < 4; k++) {
                        final TextureCoordinate old = face.textureCoordinates[k];
                        face.textureCoordinates[k] = new TextureCoordinate(old.u / 2, old.v / 2);
                    }
                }
            }
            if (less) group.faces.remove(5);
            GL11.glColor3d(random.nextDouble(), random.nextDouble(), random.nextDouble());
            game.func_78373_b(moved ? 3 : 0, 0, 0);
            DisplayListManager.recording = round % 11 == 5;
            TessellatorManager.capturing = round % 13 == 6;
            ModelPart.enabled = false;
            group.render();
            final String before = drawn();
            ModelPart.enabled = true;
            group.render();
            check(before.equals(drawn()), "same picture in round " + round);
            buffers = Math.max(buffers, TessellatorManager.alive);
        }
        DisplayListManager.recording = TessellatorManager.capturing = false;
        game.func_78373_b(0, 0, 0);
        check(buffers == 1 && TessellatorManager.alive == 1, "one buffer at a time");
        // A model that moves by itself goes back to the original draw, without a buffer left behind.
        for (int round = 0; round < 60; round++) {
            for (Face face : group.faces) face.vertices[0].x += 1;
            ModelPart.enabled = false;
            group.render();
            final String before = drawn();
            ModelPart.enabled = true;
            group.render();
            check(before.equals(drawn()), "same moving picture");
        }
        check(TessellatorManager.alive == 0, "no buffer for a moving model");
        System.out.println("PARTS PASS");
    }

    private static void mirror() throws Exception {
        // The class as the mod has it, from the loader that transforms nothing.
        final ClassLoader plainLoader = Launch.class.getClassLoader();
        final Class<?> plainRender = plainLoader.loadClass(TileRenderWallMirror.class.getName());
        final Class<?> plainTile = plainLoader.loadClass(TileEntityWallMirror.class.getName());
        GL11.glColor3d(1, 1, 1);
        plainRender.getMethod("renderTileEntityAt", plainTile, double.class, double.class, double.class, float.class)
            .invoke(plainRender.newInstance(), plainTile.newInstance(), 0, 0, 0, 0);
        final int plain = GL11.draws;
        final String before = drawn();
        final TileRenderWallMirror render = new TileRenderWallMirror();
        final TileEntityWallMirror tile = new TileEntityWallMirror();
        MirrorFrame.enabled = false;
        render.renderTileEntityAt(tile, 0, 0, 0, 0);
        check(before.equals(drawn()), "same mirror without buffers");
        MirrorFrame.enabled = true;
        int buffered = 0;
        for (int round = 0; round < 20; round++) {
            DisplayListManager.recording = round == 0 || round == 9;
            render.renderTileEntityAt(tile, 0, 0, 0, 0);
            buffered = GL11.draws;
            check(GL11.color[0] == 1 && GL11.color[1] == 1 && GL11.color[2] == 1, "white afterwards");
            check(before.equals(drawn()), "same mirror in round " + round);
        }
        check(buffered == 3, "glass, frame, glass: " + buffered);
        System.out.println("MIRROR PASS draws " + plain + " -> " + buffered);
    }

    // ---- Lookups remembered

    public static class Parent {
        private int hidden = 7;
        public String shown = "x";
    }

    private static void lookups() throws Exception {
        for (boolean on : new boolean[] {true, false}) {
            FrameCosts.enabled = on;
            check(Arrays.asList(FrameCosts.getDeclaredMethods(Parent.class)).equals(Arrays.asList(Parent.class.getDeclaredMethods())), "methods");
            check(FrameCosts.getDeclaredField(Parent.class, "hidden").equals(Parent.class.getDeclaredField("hidden")), "field");
            for (int k = 0; k < 2; k++) {
                try {
                    FrameCosts.getDeclaredField(Parent.class, "missing");
                    check(false, "a field that is not there");
                } catch (NoSuchFieldException expected) {
                }
                final TickHandlerClient galaxy = new TickHandlerClient();
                check(galaxy.onRenderTick("no.such.Class") == null, "a class that is not there");
                check(galaxy.onRenderTick("am2.AMEventHandler") == AMEventHandler.class, "a class that is there");
                final PlayerAether aether = new PlayerAether();
                check(aether.onUpdate(new PlayerAether.Player(true)) && !aether.onUpdate(new PlayerAether.Player(false)), "private value");
            }

            final AMEventHandler ars = new AMEventHandler();
            final UUID id = new UUID(1, 2);
            AMEventHandler.slowedEntitiesUUIDs.clear();
            check(!ars.onEntityLiving(id) && ars.asked.isEmpty() == on, "nobody slowed");
            AMEventHandler.slowedEntitiesUUIDs.put(id.toString(), 1);
            check(ars.onEntityLiving(id) && !ars.onEntityLiving(new UUID(1, 3)), "one slowed");

            final PGCommonEventHandler playground = new PGCommonEventHandler();
            final ItemStack found = PGContingencyTypesHelper.found = (ItemStack) unsafe().allocateInstance(ItemStack.class);
            check(playground.onLivingUpdate("spell", 1) == found, "contingency spell");
            final int calls = IndependentCompatibilityTransform.calls;
            check(playground.onLivingUpdate("none", 1) == null, "no contingency spell");
            check(IndependentCompatibilityTransform.calls == (on ? calls : calls + 1), "the slow search is skipped");
        }
        FrameCosts.enabled = true;
        System.out.println("LOOKUPS PASS");
    }

    /** An entity without effects is skipped, except when new and in the update after its last effect. */
    private static void buffs() throws Exception {
        final BuffStatModifiers modifiers = new BuffStatModifiers();
        final EntityLivingBase pig = (EntityLivingBase) unsafe().allocateInstance(EntityPig.class);
        final Map<Object, Object> effects = new HashMap<>();
        for (Field field : EntityLivingBase.class.getDeclaredFields()) {
            if (field.getName().equals("field_70713_bf")) {
                field.setAccessible(true);
                unsafe().putObject(pig, unsafe().objectFieldOffset(field), effects);
            }
        }
        for (boolean remote : new boolean[] {true, false}) {
            pig.field_70170_p = world(remote);
            pig.field_70173_aa = 10;
            check(runs(modifiers, pig) == 1, "new entity");
            pig.field_70173_aa = 100;
            check(runs(modifiers, pig) == 0, "no effect");
            effects.put(1, "effect");
            check(runs(modifiers, pig) == 1 && runs(modifiers, pig) == 1, "with an effect");
            effects.clear();
            check(runs(modifiers, pig) == 1 && runs(modifiers, pig) == 0, "once after the effect");
        }
        System.out.println("BUFFS PASS");
    }

    private static int runs(BuffStatModifiers modifiers, EntityLivingBase entity) {
        final int before = modifiers.runs;
        modifiers.applyStatModifiersBasedOnBuffs(entity);
        return modifiers.runs - before;
    }

    // ---- Fish: they live and spawn as before until there is a crowd

    public abstract static class Sea extends World {
        long time;
        List<Object> near;

        private Sea() {
            super(null, null, null, (net.minecraft.world.WorldProvider) null, null);
        }

        @Override
        public long func_82737_E() {
            return time;
        }

        @Override
        public List<?> func_72872_a(Class type, AxisAlignedBB box) {
            return near;
        }
    }

    public static class Water extends Sea {
        @Override
        protected net.minecraft.world.chunk.IChunkProvider func_72970_h() {
            return null;
        }

        @Override
        protected int func_152379_p() {
            return 0;
        }

        @Override
        public net.minecraft.entity.Entity func_73045_a(int id) {
            return null;
        }
    }

    private static Sea world(boolean remote) throws Exception {
        final Sea sea = (Sea) unsafe().allocateInstance(Water.class);
        sea.field_72995_K = remote;
        for (String name : new String[] {"field_72996_f", "field_73010_i"}) {
            unsafe().putObject(sea, unsafe().objectFieldOffset(World.class.getField(name)), new ArrayList<Object>());
        }
        sea.near = new ArrayList<Object>();
        return sea;
    }

    // ---- Magnets: each one gives way to another magnet in the same cases, without asking for every position

    public static class Ground extends Water {
        Map<Long, Chunk> chunks;
        int asked;

        @Override
        public IChunkProvider func_72863_F() {
            return (IChunkProvider) Proxy.newProxyInstance(Ground.class.getClassLoader(), new Class<?>[] { IChunkProvider.class },
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] at) {
                        check("func_73149_a".equals(method.getName()), "only asks whether a chunk is loaded");
                        return chunks.containsKey(key((Integer) at[0], (Integer) at[1]));
                    }
                });
        }

        static long key(int x, int z) {
            return (long) x << 32 | z & 0xFFFFFFFFL;
        }

        @Override
        public Chunk func_72964_e(int x, int z) {
            return chunks.get(key(x, z));
        }

        @Override
        public TileEntity func_147438_o(int x, int y, int z) {
            asked++;
            final Chunk chunk = func_72964_e(x >> 4, z >> 4);
            if (chunk == null) return null;
            for (Object machine : chunk.field_150816_i.values()) {
                final TileEntity at = (TileEntity) machine;
                if (at.field_145851_c == x && at.field_145848_d == y && at.field_145849_e == z && !at.func_145837_r()) return at;
            }
            return null;
        }
    }

    private static void magnets() throws Exception {
        final Random random = new Random(68);
        int blocked = 0, before = 0, after = 0;
        for (int round = 0; round < 120; round++) {
            final Ground ground = (Ground) unsafe().allocateInstance(Ground.class);
            ground.chunks = new HashMap<>();
            final net.minecraft.world.WorldProvider provider = new net.minecraft.world.WorldProvider();
            provider.time = random.nextInt(3) == 0 ? random.nextInt(100) : 10 * random.nextInt(10);
            unsafe().putObject(ground, unsafe().objectFieldOffset(World.class.getField("field_73011_w")), provider);
            final List<TileEntityMagnet> magnets = new ArrayList<>();
            for (int i = 1 + random.nextInt(4); i > 0; i--) {
                final TileEntity machine = i == 4 ? new TileEntity() : new TileEntityMagnet();
                machine.field_145851_c = random.nextInt(30) - 15;
                machine.field_145848_d = 64 + random.nextInt(25);
                machine.field_145849_e = random.nextInt(30) - 15;
                machine.func_145834_a(ground);
                if (random.nextInt(6) == 0) machine.func_145843_s();
                final long key = Ground.key(machine.field_145851_c >> 4, machine.field_145849_e >> 4);
                Chunk chunk = ground.chunks.get(key);
                if (chunk == null) {
                    chunk = (Chunk) unsafe().allocateInstance(Chunk.class);
                    unsafe().putObject(chunk, unsafe().objectFieldOffset(Chunk.class.getField("field_150816_i")), new HashMap<Object, Object>());
                    ground.chunks.put(key, chunk);
                }
                @SuppressWarnings("unchecked")
                final Map<Object, Object> machines = chunk.field_150816_i;
                machines.put(machines.size(), machine);
                if (machine instanceof TileEntityMagnet) magnets.add((TileEntityMagnet) machine);
            }
            for (TileEntityMagnet magnet : magnets) {
                final int[][] seen = new int[2][];
                for (int k = 0; k < 2; k++) {
                    MagnetScan.enabled = k == 1;
                    magnet.pulls = magnet.rests = magnet.ticks = ground.asked = 0;
                    magnet.updateEntityServer();
                    seen[k] = new int[] { magnet.ticks, magnet.pulls, magnet.rests };
                    if (k == 0) before += ground.asked;
                    else after += ground.asked;
                }
                check(Arrays.equals(seen[0], seen[1]), "same tick " + Arrays.toString(seen[0]) + Arrays.toString(seen[1]));
                if (provider.time % 10 == 0 && seen[0][1] == 0) blocked++;
            }
        }
        check(blocked > 20 && after == 0, "blocked " + blocked + ", asked " + after);
        System.out.println("MAGNETS PASS blocked=" + blocked + " asked " + before + " -> " + after);
    }

    private static void fish() throws Exception {
        final EntityNautilus fish = (EntityNautilus) unsafe().allocateInstance(EntityNautilus.class);
        final Sea server = world(false);
        unsafe().putObject(fish, unsafe().objectFieldOffset(net.minecraft.entity.Entity.class.getField("field_70121_D")),
            AxisAlignedBB.func_72330_a(0, 0, 0, 1, 1, 1));
        fish.field_70163_u = 1;
        fish.field_70170_p = server;
        check(fish.func_70601_bi(), "spawns in an empty sea");
        fish.field_70163_u = -1;
        check(!fish.func_70601_bi(), "its own rule still counts");
        fish.field_70163_u = 1;
        for (int i = 0; i < 12; i++) server.near.add(fish);
        check(!fish.func_70601_bi(), "not in a crowd");
        server.near.clear();
        for (int i = 0; i < 40; i++) server.field_72996_f.add(fish);
        server.time = 100;
        check(!fish.func_70601_bi(), "not past the limit of the world");
        server.field_72996_f.clear();
        server.time = 200;
        check(fish.func_70601_bi(), "again when they are gone");
        check(mates(fish) == 1, "a grown fish looks for a mate on the server");
        final EntityNautilus mate = (EntityNautilus) unsafe().allocateInstance(EntityNautilus.class);
        mate.field_70170_p = server;
        unsafe().putObject(mate, unsafe().objectFieldOffset(net.minecraft.entity.Entity.class.getField("field_70121_D")),
            AxisAlignedBB.func_72330_a(0, 0, 0, 1, 1, 1));
        age(mate, 0);
        fish.other = mate;
        check(fish.mate() && fish.func_70874_b() == 12000 && mate.func_70874_b() == 12000, "both have mated");
        age(fish, 11999);
        check(!fish.mate(), "not again before it is grown");
        fish.field_70170_p = world(true);
        check(mates(fish) == 0, "never on the client");
        System.out.println("FISH PASS");
    }

    private static int mates(EntityFishBase fish) throws Exception {
        if (!fish.field_70170_p.field_72995_K) age(fish, 0);
        final int before = fish.searches;
        final Object mate = fish.getClosestMate();
        check(mate == null == (fish.searches == before), "result of the search");
        return fish.searches - before;
    }

    /** func_70874_b reads the age from the data watcher. */
    private static void age(EntityFishBase fish, int age) throws Exception {
        final net.minecraft.entity.DataWatcher watcher = new net.minecraft.entity.DataWatcher(fish);
        watcher.func_75682_a(12, age);
        final Field field = net.minecraft.entity.Entity.class.getDeclaredField("field_70180_af");
        unsafe().putObject(fish, unsafe().objectFieldOffset(field), watcher);
    }

    // ---- The small cubes of DragonAPI: the same triangles, in the same order and color, then the same lines

    private static void cubes() {
        for (boolean edge : new boolean[] {false, true}) {
            final List<String> before = cube(false, edge);
            check(GL11.draws == (edge ? 28 : 14), "draws of the original " + GL11.draws);
            final List<String> after = cube(true, edge);
            check(GL11.draws == (edge ? 2 : 1) && GL11.width == 1, "draws of a cube " + GL11.draws);
            for (String kind : new String[] {"4 ", "1 "}) {
                check(only(before, kind).equals(only(after, kind)), "the same cube, outline " + edge);
                check(only(after, kind).isEmpty() == (!edge && "1 ".equals(kind)), "something drawn");
            }
        }
        System.out.println("CUBES PASS");
    }

    private static List<String> cube(boolean enabled, boolean edge) {
        CubeFaces.enabled = enabled;
        GL11.drawn.clear();
        GL11.draws = 0;
        Tessellator.kinds.clear();
        new TruncatedCube().render(3, 4, 5, 0xBE123456, 0x96654321, edge, 2);
        final List<String> all = new ArrayList<>();
        for (int i = 0; i < GL11.drawn.size(); i++) all.add(Tessellator.kinds.get(i) + Arrays.toString(GL11.drawn.get(i)));
        CubeFaces.enabled = true;
        return all;
    }

    /** Only the triangles, or only the lines, without the width that triangles ignore. */
    private static List<String> only(List<String> all, String kind) {
        final List<String> some = new ArrayList<>();
        for (String one : all) if (one.startsWith(kind)) some.add("4 ".equals(kind) ? one.replaceFirst(" [0-9.]+\\[", "[") : one);
        return some;
    }

    // ---- JourneyMap: a chunk listed twice does not break the outline of the loaded chunks

    private static void outline() throws Exception {
        final List<Chunk> chunks = new ArrayList<>();
        for (int[] at : new int[][] {{0, 0}, {1, 0}, {0, 1}, {-1, -1}, {4, 4}}) {
            final Chunk chunk = (Chunk) unsafe().allocateInstance(Chunk.class);
            unsafe().putInt(chunk, unsafe().objectFieldOffset(Chunk.class.getField("field_76635_g")), at[0]);
            unsafe().putInt(chunk, unsafe().objectFieldOffset(Chunk.class.getField("field_76647_h")), at[1]);
            chunks.add(chunk);
        }
        final List<String> once = LoadedChunksToPoints.recalculateChunks(chunks);
        check(!once.isEmpty(), "an outline");
        for (int i = 0; i < 5; i++) {
            chunks.add(chunks.get(i));
            check(LoadedChunksToPoints.recalculateChunks(chunks).equals(once), "the same outline with a chunk twice");
        }
        System.out.println("OUTLINE PASS");
    }

    // ---- Mekanism: cables of one shape share a mesh, and the original draws whenever Angelica cannot

    private static void contents() {
        final RenderPartTransmitter renderer = new RenderPartTransmitter();
        final Vector3 at = new Vector3();
        at.x = 7;
        MekanismRenderer.energyIcon = icon();
        MekanismRenderer.heatIcon = icon();
        renderer.renderContents(cable(0.5, 0), at);
        check(renderer.originals == 1 && TesrMeshCache.keys.isEmpty(), "outside a pass of Angelica the original draws");
        TesrBatchRenderer.pass = true;
        renderer.renderContents(cable(0.5, 0), at);
        renderer.renderContents(cable(1, 0), at);
        renderer.renderContents(cable(1, 1), at);
        renderer.renderContents(cable(0, 0), at);
        check(renderer.originals == 1 && TesrMeshCache.keys.size() == 3, "the meshes draw, and nothing for an empty cable");
        check(TesrMeshCache.keys.get(0) == TesrMeshCache.keys.get(1), "one mesh for one shape");
        check(TesrMeshCache.keys.get(0) != TesrMeshCache.keys.get(2), "another mesh for other connections");
        check(TesrMeshCache.states.get(0).equals("[1.0, 1.0, 1.0, " + 127 / 255F + "] light 240.0/240.0 at 7.0,0.0,0.0 cull true 1028"),
            "state of a mesh: " + TesrMeshCache.states.get(0));
        check(GL11.depth == 0 && !GL11.glIsEnabled(2884) && "160.0/80.0".equals(GL11.light) && GL11.tint[3] == 1, "state given back");
        PipeContents.enabled = false;
        renderer.renderContents(cable(1, 0), at);
        check(renderer.originals == 2 && TesrMeshCache.keys.size() == 3, "the switch");
        PipeContents.enabled = true;
        TesrBatchRenderer.pass = false;
        System.out.println("CONTENTS PASS");
    }

    private static PartUniversalCable cable(double power, final int turn) {
        final PartUniversalCable cable = new PartUniversalCable() {
            @Override
            public ConnectionType getConnectionType(ForgeDirection side) {
                return ConnectionType.values()[(side.ordinal() + turn) % 4];
            }
        };
        cable.currentPower = power;
        return cable;
    }

    private static IIcon icon() {
        return (IIcon) Proxy.newProxyInstance(FrameCostGate.class.getClassLoader(), new Class<?>[] {IIcon.class}, new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) {
                return null;
            }
        });
    }

    // ---- Priorities

    private static void priorities() throws Exception {
        final Method sweep = ThreadPriorities.class.getDeclaredMethod("sweep", Thread[].class);
        sweep.setAccessible(true);
        final Thread client = new Thread("Client thread"), server = new Thread("Server thread"), heir = new Thread("heir");
        final Thread low = new Thread("low"), high = new Thread("high");
        heir.setPriority(9);
        low.setPriority(1);
        high.setPriority(10);
        final Object threads = new Thread[] {client, server, heir, low, high, null, null};
        check((Boolean) sweep.invoke(null, threads), "raised");
        check(!(Boolean) sweep.invoke(null, threads), "nothing left to do");
        check(client.getPriority() == 9 && server.getPriority() == 7 && heir.getPriority() == 5 && low.getPriority() == 1
            && high.getPriority() == 10, "priorities");
        System.out.println("PRIORITIES PASS");
    }

    private static Unsafe unsafe() throws Exception {
        final Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (Unsafe) field.get(null);
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
