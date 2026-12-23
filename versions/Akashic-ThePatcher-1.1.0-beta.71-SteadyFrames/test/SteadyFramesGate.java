import Reika.DragonAPI.Libraries.World.ReikaWorldHelper;
import Reika.RotaryCraft.Base.TileEntity.RemoteControlMachine;
import Reika.RotaryCraft.TileEntities.Auxiliary.TileEntityScreen;
import com.akashic.thepatcher.module.steady.FrameBudget;
import com.akashic.thepatcher.module.steady.MapPictures;
import com.akashic.thepatcher.module.steady.PlayersStay;
import com.akashic.thepatcher.module.steady.RecipeLooks;
import com.akashic.thepatcher.module.steady.ShaderVariants;
import com.akashic.thepatcher.module.steady.SteadyTransformer;
import com.akashic.thepatcher.module.steady.Sweep;
import com.akashic.thepatcher.module.steady.TickPacing;
import am2.blocks.tileentities.TileEntityAstralBarrier;
import am2.utility.DimensionUtilities;
import dev.rndmorris.salisarcana.notifications.Updater;
import forestry.apiculture.render.ParticleRenderer;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;
import kamkeel.npcs.controllers.data.attribute.requirement.types.SoulbindRequirement;
import journeymap.client.texture.RegionTexture;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

import ic2.core.network.NetworkManagerClient;
import mekanism.common.util.RecipeUtils;
import tconstruct.tools.inventory.CraftingStationContainer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import net.p455w0rd.wirelesscraftingterminal.handlers.VersionCheckHandler;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** The rules that decide what waits, against a clock that the gate moves, and the edited loops of the mods against the plain ones. */
public final class SteadyFramesGate {

    private static final long MS = 1000000L;

    public static void main(String[] args) throws Exception {
        final List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        Launch.classLoader = new LaunchClassLoader(path.toArray(new URL[0]));
        Launch.blackboard = new HashMap<>();
        Launch.classLoader.registerTransformer(SteadyTransformer.class.getName());
        Thread.currentThread().setContextClassLoader(Launch.classLoader);
        try {
            final Class<?> gate = Class.forName(SteadyFramesGate.class.getName(), true, Launch.classLoader);
            for (String test : new String[] {"shapes", "targets", "ticks", "budget", "sweep", "particles", "pictures", "variants", "versions", "noise", "recipes", "errors", "cameras", "barriers", "players"}) {
                gate.getMethod(test).invoke(null);
                System.out.println(test + " PASS");
            }
            System.out.println("STEADY_FRAMES_GATE PASS java " + System.getProperty("java.version"));
        } catch (InvocationTargetException e) {
            e.getCause().printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static byte[] bytes(String name) throws Exception {
        try (InputStream in = Launch.classLoader.getResourceAsStream(name + ".class")) {
            final java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            for (int one; (one = in.read()) >= 0;) all.write(one);
            return all.toByteArray();
        }
    }

    public static void shapes() throws Exception {
        final SteadyTransformer transformer = new SteadyTransformer();
        final byte[] other = bytes("net/minecraft/util/Timer");
        for (String name : new String[] {"Reika.DragonAPI.Instantiable.Rendering.ParticleEngine$ParticleList",
            "forestry.apiculture.render.ParticleRenderer", "ic2.core.util.ParticleRenderer", "am2.particles.ParticleRenderer",
            "journeymap.client.texture.RegionTexture", "com.gtnewhorizons.angelica.glsm.ffp.ShaderCache",
            "net.minecraft.client.renderer.texture.SimpleTexture", "dev.rndmorris.salisarcana.notifications.Updater",
            "net.p455w0rd.wirelesscraftingterminal.handlers.VersionCheckHandler", "Reika.DragonAPI.Libraries.World.ReikaWorldHelper",
            "kamkeel.npcs.controllers.data.attribute.requirement.types.SoulbindRequirement", "ic2.core.network.NetworkManagerClient", "appeng.me.GridAccessException",
            "cofh.lib.util.helpers.ItemHelper", "Reika.RotaryCraft.TileEntities.Auxiliary.TileEntityScreen", "am2.utility.DimensionUtilities",
            "some.other.Type"}) {
            check(transformer.transform(name, name, other) == other, "another shape comes back untouched: " + name);
        }
        for (String name : new String[] {"com.gtnewhorizons.angelica.glsm.ffp.ShaderCache", "net.minecraft.client.renderer.texture.SimpleTexture"}) {
            final byte[] real = bytes(name.replace('.', '/'));
            check(transformer.transform(name, name, real) != real, "edits " + name);
        }
        // Java checks the edited method.
        check(Class.forName("net.minecraft.client.renderer.texture.SimpleTexture").getDeclaredMethods().length > 0, "loads");
    }

    /** The places that the mixins name, in the game itself: each exactly once. */
    public static void targets() throws Exception {
        final ClassNode game = new ClassNode();
        new ClassReader(bytes("net/minecraft/client/Minecraft")).accept(game, 0);
        int loops = 0, tasks = 0, heads = 0;
        for (MethodNode method : game.methods) {
            if (method.name.equals("func_71411_J")) heads++;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (method.name.equals("func_71411_J") && insn instanceof FieldInsnNode && ((FieldInsnNode) insn).name.equals("field_74280_b")) loops++;
                if (method.name.equals("func_71407_l") && insn instanceof MethodInsnNode && ((MethodInsnNode) insn).owner.equals("java/util/Queue")
                    && ((MethodInsnNode) insn).name.equals("isEmpty")) tasks++;
            }
        }
        final ClassNode crafting = new ClassNode();
        new ClassReader(bytes("net/minecraft/item/crafting/CraftingManager")).accept(crafting, 0);
        int zeros = 0, asks = 0;
        for (MethodNode method : crafting.methods) {
            if (!method.name.equals("func_82787_a")) continue;
            boolean repaired = false, listed = false;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode) {
                    final MethodInsnNode call = (MethodInsnNode) insn;
                    repaired |= call.name.equals("<init>") && call.desc.equals("(Lnet/minecraft/item/Item;II)V");
                    listed |= call.owner.equals("java/util/List") && call.name.equals("size");
                    if (call.name.equals("func_77569_a")) asks++;
                }
                if (repaired && !listed && insn.getOpcode() == 3) zeros++;
            }
        }
        check(zeros == 1 && asks == 1, "one loop over recipes: " + zeros + " " + asks);
        check(heads == 1 && loops == 1 && tasks == 1, "one loop over ticks and one over tasks: " + loops + " " + tasks);
    }

    // Ticks

    /** The game: a clock that owes a tick every 50 ms and forgets what is more than 10 late, and one loop per frame. */
    private static final class Game {
        final Method limit;
        long now = 1000 * MS;
        double partial;
        long lastFrame = now;
        int owed, ran, mostInFrame, frames;
        long longest;
        double tick, draw;

        Game() throws Exception {
            limit = TickPacing.class.getDeclaredMethod("limit", int.class, long.class);
            limit.setAccessible(true);
            final Method off = TickPacing.class.getDeclaredMethod("off", int.class);
            off.setAccessible(true);
            off.invoke(null, 0);
        }

        void frame(double extra) throws Exception {
            final long began = now;
            partial += (now - lastFrame) / 50e6;
            lastFrame = now;
            int elapsed = (int) partial;
            partial -= elapsed;
            if (elapsed > 10) elapsed = 10;
            owed += elapsed;
            TickPacing.frame();
            int count = 0;
            for (int i = 0; i < (Integer) limit.invoke(null, elapsed, now); i++) {
                now += (long) (tick * MS);
                count++;
            }
            ran += count;
            mostInFrame = Math.max(mostInFrame, count);
            now += (long) ((draw + extra) * MS);
            frames++;
            longest = Math.max(longest, now - began);
        }

        void frames(double seconds) throws Exception {
            for (long end = now + (long) (seconds * 1000 * MS); now < end;) frame(0);
        }

        void reset() {
            owed = ran = mostInFrame = frames = 0;
            longest = 0;
        }
    }

    public static void ticks() throws Exception {
        // Normal play: every tick runs in the frame in which it is due.
        final Game normal = new Game();
        normal.tick = 10;
        normal.draw = 8;
        normal.frames(5);
        check(normal.ran == normal.owed && normal.ran >= 99, "20 ticks per second: " + normal.ran + " of " + normal.owed);

        // A freeze of half a second: the late ticks all run, spread over frames.
        normal.reset();
        normal.frame(500);
        normal.reset();
        normal.frames(2);
        check(normal.longest < 45 * MS, "no long frame after a freeze: " + normal.longest / MS);
        check(normal.mostInFrame <= 2, "few ticks per frame: " + normal.mostInFrame);
        check(normal.ran == normal.owed && normal.ran >= 48, "no tick lost: " + normal.ran + " of " + normal.owed);

        // A base whose tick takes 45 ms: before, one freeze was enough to have 10 ticks in every frame from then on.
        final Game base = new Game();
        base.tick = 45;
        base.draw = 18;
        base.frames(2);
        base.frame(2000);
        base.reset();
        base.frames(5);
        check(base.longest < 120 * MS, "the picture keeps moving: " + base.longest / MS);
        check(base.frames >= 60, "about 15 frames per second: " + base.frames / 5.0);
        check(base.ran >= 60, "about 15 ticks per second: " + base.ran / 5.0);

        // Slow drawing with cheap ticks: the game keeps its speed.
        final Game slow = new Game();
        slow.tick = 12;
        slow.draw = 130;
        slow.frames(3);
        slow.reset();
        slow.frames(10);
        check(slow.ran >= slow.owed - 1 && slow.ran >= 195, "full speed at 5 frames per second: " + slow.ran);

        // Never more than the game would run, whatever happens.
        final Random random = new Random(7);
        final Game any = new Game();
        for (int i = 0; i < 20000; i++) {
            any.tick = random.nextInt(10) == 0 ? random.nextInt(80) : random.nextInt(15);
            any.draw = random.nextInt(30);
            any.frame(random.nextInt(50) == 0 ? random.nextInt(1500) : 0);
            check(any.ran <= any.owed, "no tick too many");
        }

        // With no world, or paused, nothing waits.
        for (int i = 0; i < 5; i++) check(TickPacing.limit(7, false) == 7, "as the game counted");
    }

    public static void budget() throws Exception {
        final FrameBudget budget = new FrameBudget();
        long now = 5 * MS;
        int frame = 0, left = 100, frames = 0;
        // 100 entries of 6 ms with 20 ms per frame and 10 ms of drawing: at least one in each frame, and at most 26 ms and an
        // eighth of the time since the first.
        final long first = now;
        while (left > 0) {
            final long start = now;
            int done = 0;
            while (left > 0 && !budget.wait(frame, now, 20 * MS)) {
                now += 6 * MS;
                left--;
                done++;
            }
            check(done >= 1 && now - start <= 26 * MS + (now - first) / 8, "one frame: " + done + " " + (now - start) / MS);
            now += 10 * MS;
            frame++;
            frames++;
        }
        budget.empty(now);
        check(frames > 8 && frames < 30, "spread: " + frames);
        // Time between the last entry and the next look at the queue is not the entry's.
        check(!budget.wait(frame, now, 20 * MS), "first");
        budget.empty(now + MS);
        check(!budget.wait(frame, now + 100 * MS, 20 * MS), "only 1 ms used so far");
        // A loop that waits for the queue inside one frame gets there.
        long inside = now + 200 * MS;
        int waits = 0;
        while (budget.wait(frame, inside, 20 * MS)) {
            inside += 50 * MS;
            waits++;
        }
        check(waits > 0 && waits < 100, "not for ever: " + waits);
    }

    // Particles

    public static void sweep() {
        final Random random = new Random(3);
        for (int round = 0; round < 3000; round++) {
            final List<Integer> plain = new ArrayList<>(), ours = new ArrayList<>();
            final int size = random.nextInt(40);
            for (int i = 0; i < size; i++) plain.add(i);
            ours.addAll(plain);
            final boolean[] dead = new boolean[size];
            for (int i = 0; i < size; i++) dead[i] = random.nextInt(3) == 0;
            final List<Integer> seen = new ArrayList<>();
            for (Iterator<Integer> it = Sweep.iterator(ours); it.hasNext();) {
                final Integer one = it.next();
                seen.add(one);
                if (dead[one]) it.remove();
            }
            check(seen.equals(plain), "each one once and in order");
            for (Iterator<Integer> it = plain.iterator(); it.hasNext();) if (dead[it.next()]) it.remove();
            check(plain.equals(ours), "the same ones stay: " + plain + " " + ours);
        }
        // Added during the loop: kept, and visited.
        final List<Integer> grows = new ArrayList<>(Arrays.asList(1, 2, 3));
        int visits = 0;
        for (Iterator<Integer> it = Sweep.iterator(grows); it.hasNext();) {
            final int one = it.next();
            visits++;
            if (one == 2) grows.add(9);
            if (one < 3) it.remove();
        }
        check(visits == 4 && grows.equals(Arrays.asList(3, 9)), "added: " + grows);
        // Emptied during the loop, as when a world unloads.
        final List<Integer> emptied = new ArrayList<>(Arrays.asList(1, 2, 3, 4));
        for (Iterator<Integer> it = Sweep.iterator(emptied); it.hasNext();) if (it.next() == 3) emptied.clear();
        check(emptied.isEmpty(), "stays empty");
        // Asking twice changes nothing, and other lists keep their own iterator.
        final List<Integer> twice = new ArrayList<>(Arrays.asList(1, 2));
        final Iterator<Integer> it = Sweep.iterator(twice);
        it.next();
        it.remove();
        check(it.hasNext() && it.hasNext() && it.next() == 2 && !it.hasNext() && !it.hasNext() && twice.equals(Arrays.asList(2)), "twice");
        check(!(Sweep.iterator(new LinkedList<Integer>()) instanceof Sweep), "only ArrayList");
    }

    public static void particles() throws Exception {
        final ParticleRenderer renderer = new ParticleRenderer();
        for (int i = 0; i < 1000; i++) renderer.particles.add(new ParticleRenderer.Particle(1 + i % 7));
        final List<ParticleRenderer.Particle> all = new ArrayList<>(renderer.particles);
        for (int tick = 1; tick <= 7; tick++) {
            renderer.run();
            int alive = 0;
            for (ParticleRenderer.Particle one : all) if (one.left > 0) alive++;
            check(renderer.particles.size() == alive, "alive after " + tick);
        }
        for (int i = 0; i < 1000; i++) check(all.get(i).updates == 1 + i % 7, "each updated once per tick until it dies");
        check(renderer.iterator.equals(Sweep.class.getName()), "Forestry uses it: " + renderer.iterator);

        final Method make = Class.forName("Reika.DragonAPI.Instantiable.Rendering.ParticleEngine").getMethod("list");
        final Object list = make.invoke(null);
        final java.lang.reflect.Field field = list.getClass().getField("particles"), iterator = list.getClass().getField("iterator");
        final Method run = list.getClass().getMethod("run");
        for (java.lang.reflect.AccessibleObject one : new java.lang.reflect.AccessibleObject[] {field, iterator, run}) one.setAccessible(true);
        @SuppressWarnings("unchecked")
        final List<int[]> particles = (List<int[]>) field.get(list);
        for (int i = 0; i < 50; i++) particles.add(new int[] {i});
        run.invoke(list);
        check(particles.size() == 48 && particles.get(0)[0] == 1, "DragonAPI: " + particles.size());
        check(iterator.get(list).equals(Sweep.class.getName()), "DragonAPI uses it");
    }

    // Pictures of the map

    public static void pictures() {
        final Random random = new Random(5);
        for (int type : new int[] {BufferedImage.TYPE_INT_ARGB, BufferedImage.TYPE_INT_RGB, BufferedImage.TYPE_4BYTE_ABGR}) {
            final BufferedImage image = new BufferedImage(512, 512, type);
            for (int i = 0; i < 512 * 512; i++) image.setRGB(i & 511, i >> 9, random.nextInt());
            same(image, type != BufferedImage.TYPE_4BYTE_ABGR);
            for (int i = 0; i < 20; i++) {
                final BufferedImage part = image.getSubimage(random.nextInt(31) * 16, random.nextInt(31) * 16, 16, 16);
                same(part, type != BufferedImage.TYPE_4BYTE_ABGR);
                same(part.getSubimage(3, 5, 7, 9), type != BufferedImage.TYPE_4BYTE_ABGR);
            }
            same(new BufferedImage(1024, 700, type), type != BufferedImage.TYPE_4BYTE_ABGR);
        }
    }

    private static void same(BufferedImage image, boolean ours) {
        final ByteBuffer bytes = RegionTexture.bytes(image);
        check(RegionTexture.own != ours, "who converted it");
        check(bytes.position() == 0 && bytes.remaining() == image.getWidth() * image.getHeight() * 4 && bytes.isDirect(), "size");
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                final int argb = image.getRGB(x, y);
                final int got = (bytes.get() & 255) << 16 | (bytes.get() & 255) << 8 | bytes.get() & 255 | (bytes.get() & 255) << 24;
                if (argb != got) throw new AssertionError(x + "," + y + " " + Integer.toHexString(argb) + " " + Integer.toHexString(got));
            }
        }
        check(ours ? MapPictures.rgba(image) != null : MapPictures.rgba(image) == null, "kind");
    }

    // Programs of the graphics card

    @SuppressWarnings("unchecked")
    public static void variants() throws Exception {
        final Method read = ShaderVariants.class.getDeclaredMethod("read", File.class);
        final Method write = ShaderVariants.class.getDeclaredMethod("write", File.class, List.class);
        final Method layout = ShaderVariants.class.getDeclaredMethod("layout");
        for (Method one : new Method[] {read, write, layout}) one.setAccessible(true);
        final String keys = (String) layout.invoke(null);
        check(keys.matches("keys [0-9a-f]+") && !keys.equals("keys 0"), "reads the keys of Angelica: " + keys);
        final File file = new File(Files.createTempDirectory("variants").toFile(), "a/list.txt");
        check(((List<String>) read.invoke(null, file)).isEmpty(), "no list yet");
        write.invoke(null, file, Arrays.asList(keys, "51000 4000", "damaged", "f0000000000000ff 1 2 3 4", "1 2 3 4 5 6", "10000 0"));
        check(read.invoke(null, file).equals(Arrays.asList("51000 4000", "f0000000000000ff 1 2 3 4", "10000 0")), "" + read.invoke(null, file));
        write.invoke(null, file, Arrays.asList("keys 123", "51000 4000"));
        check(((List<String>) read.invoke(null, file)).isEmpty(), "another Angelica");
    }

    // Questions to web sites

    public static void versions() throws Exception {
        final VersionCheckHandler terminal = new VersionCheckHandler();
        final long start = System.nanoTime();
        terminal.tick();
        check(System.nanoTime() - start < 200 * MS && !terminal.done, "the tick does not wait");
        for (int i = 0; i < 100 && !terminal.done; i++) {
            Thread.sleep(20);
            terminal.tick();
        }
        check(terminal.done && "player".equals(terminal.told) && terminal.asks == 1, "told once the answer is there");
        check(terminal.asked != Thread.currentThread(), "asked on another thread");

        final Updater updater = new Updater();
        final Object event = new Object();
        updater.onLogin(event);
        for (int i = 0; i < 100 && updater.told == null; i++) Thread.sleep(20);
        final SoulbindRequirement binding = new SoulbindRequirement();
        final long shown = System.nanoTime();
        check("...".equals(binding.getTooltipValue("a")) && "...".equals(binding.getTooltipValue("a")), "says that it does not know yet");
        check("...".equals(binding.getTooltipValue("nobody")), "nor this one");
        check(System.nanoTime() - shown < 200 * MS, "drawing does not wait");
        for (int i = 0; i < 100 && "...".equals(binding.getTooltipValue("a")); i++) Thread.sleep(20);
        Thread.sleep(400);
        check("name of a".equals(binding.getTooltipValue("a")) && "...".equals(binding.getTooltipValue("nobody")), "the answer");
        check(binding.asks.get() == 2, "each asked once: " + binding.asks);
        check(updater.told == event && updater.asked != Thread.currentThread(), "asked on another thread, with the same event");
    }

    // Temperatures

    public static void noise() {
        final Object first = ReikaWorldHelper.noise(5);
        check(ReikaWorldHelper.noise(5) == first && ReikaWorldHelper.made == 1, "one generator for each world");
        check(ReikaWorldHelper.noise(6) != first && ReikaWorldHelper.noise(5) == first && ReikaWorldHelper.made == 2, "another world");
    }

    // Exceptions that are thrown again and again for the same answer

    private static final class Camera extends RemoteControlMachine {
        Camera(int... colors) {
            this.colors = colors;
        }
    }

    /** The screen of RotaryCraft finds the camera that the mod finds, without going through every block. */
    public static void cameras() throws Exception {
        final java.lang.reflect.Field count = Class.forName("com.akashic.thepatcher.module.steady.ScreenCameras").getDeclaredField("searches");
        count.setAccessible(true);
        final Item dye = new Item();
        final Random random = new Random(71);
        TileEntityScreen.range = 64;
        final SmallWorld world = SmallWorld.create();
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) world.load(x, z);
        final TileEntityScreen screen = new TileEntityScreen();
        world.put(screen, -3, 70, 5);
        final int[] here = {-3, 70, 5};
        for (int i = 0; i < 3; i++) screen.inv[i] = new ItemStack(dye, 1, 4);

        // None, for a second: one search, and no block asked.
        for (world.time = 100; world.time < 140; world.time += 8) check(Arrays.equals(screen.camera(world), here), "no camera");
        check(count.getInt(null) == 2 && world.asked == 0, "one search a second: " + count.getInt(null) + ", " + world.asked);

        // At the edge of the reach, one past it, and with other colors.
        final Camera far = new Camera(4, 4, 4);
        world.put(far, -3 + 65, 70, 5);
        world.put(new Camera(4, 4, 5), 0, 70, 0);
        // Its colors have not arrived yet; the mod's own search fails on one of these.
        final Camera blank = new Camera();
        world.put(blank, 1, 70, 0);
        world.time += 40;
        check(Arrays.equals(screen.camera(world), here), "past the reach");
        world.take(far);
        world.put(far, -3 + 64, 70 + 64, 5 - 64);
        world.time += 40;
        check(Arrays.equals(screen.camera(world), new int[] {61, 134, -59}), "at the edge");
        final int before = count.getInt(null);
        check(Arrays.equals(screen.camera(world), new int[] {61, 134, -59}) && count.getInt(null) == before, "remembers");
        far.colors = new int[] {1, 2, 3};
        check(Arrays.equals(screen.camera(world), here), "other colors now");
        far.colors = new int[] {4, 4, 4};
        screen.activate(null);
        check(Arrays.equals(screen.camera(world), new int[] {61, 134, -59}) && screen.clicks == 1, "a click looks again");
        world.take(far);
        check(Arrays.equals(screen.camera(world), here), "taken away");
        world.put(far, 61, 134, -59);
        world.time = 3;
        check(Arrays.equals(screen.camera(world), new int[] {61, 134, -59}), "the clock was set back");
        world.unload(3, -4);
        check(Arrays.equals(screen.camera(world), here), "its chunk is gone");
        world.load(3, -4);
        screen.inv[1] = null;
        check(Arrays.equals(screen.camera(world), here), "an empty slot");

        world.take(blank);
        // Many cameras: always the one that the mod itself picks.
        TileEntityScreen.range = 64;
        int found = 0;
        for (int round = 0; round < 12; round++) {
            final List<Camera> all = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                final Camera camera = new Camera(random.nextInt(2), random.nextInt(2), random.nextInt(2));
                world.put(camera, random.nextInt(140) - 70, 10 + random.nextInt(130), random.nextInt(140) - 70);
                all.add(camera);
            }
            for (int i = 0; i < 3; i++) screen.inv[i] = new ItemStack(dye, 1, random.nextInt(2));
            screen.activate(null);
            final int[] slow = screen.slow(world);
            check(Arrays.equals(screen.camera(world), slow == null ? here : slow), "round " + round);
            if (slow != null) found++;
            for (Camera camera : all) world.take(camera);
        }
        check(found > 8, "rounds with a camera: " + found);
    }

    /** A chunk that leaves takes its entities with it, but no player. */
    public static void players() throws Exception {
        final java.lang.reflect.Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        final sun.misc.Unsafe unsafe = (sun.misc.Unsafe) field.get(null);
        final Object player = unsafe.allocateInstance(net.minecraft.client.entity.EntityOtherPlayerMP.class);
        final Object pig = unsafe.allocateInstance(net.minecraft.entity.passive.EntityPig.class);
        final Object item = unsafe.allocateInstance(net.minecraft.entity.item.EntityItem.class);
        final List<Object> animals = Arrays.asList(pig, item);
        check(PlayersStay.without(animals) == animals, "the list of the game itself");
        final List<Object> all = new ArrayList<>(Arrays.asList(pig, player, item));
        final List<?> leaving = PlayersStay.without(all);
        check(leaving.size() == 2 && leaving.get(0) == pig && leaving.get(1) == item && all.size() == 3, "the others leave, in order");

        final ClassNode world = new ClassNode();
        new ClassReader(bytes("net/minecraft/world/World")).accept(world, 0);
        int unloads = 0;
        for (MethodNode method : world.methods) if (method.name.equals("func_72828_b") && method.desc.equals("(Ljava/util/List;)V")) unloads++;
        check(unloads == 1, "the place in World");
    }

    /** Ars Magica 2 looks for a barrier only where one can be. */
    public static void barriers() throws Exception {
        final SmallWorld world = SmallWorld.create();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) world.load(x, z);
        final ArrayList<Long> keys = new ArrayList<>();
        world.put(new Camera(1, 1, 1), 3, 64, 3);
        check(DimensionUtilities.GetBlockingAstralBarrier(world, 0, 64, 0, keys) == null && DimensionUtilities.searches == 0 && world.asked == 0,
            "none, without a search");
        final TileEntityAstralBarrier barrier = new TileEntityAstralBarrier();
        for (int[] at : new int[][] {{20, 84, -20}, {-20, 44, 20}, {0, 64, 0}}) {
            world.put(barrier, at[0], at[1], at[2]);
            check(DimensionUtilities.GetBlockingAstralBarrier(world, 0, 64, 0, keys) == barrier, "at the edge of the reach");
            world.take(barrier);
        }
        check(DimensionUtilities.searches == 3, "the mod's own search");
        // In a chunk in reach but one block too far: the mod says no by itself.
        world.put(barrier, 21, 64, 0);
        check(DimensionUtilities.GetBlockingAstralBarrier(world, 0, 64, 0, keys) == null && DimensionUtilities.searches == 4, "too far");
        world.take(barrier);
        world.unload(1, 1);
        check(DimensionUtilities.GetBlockingAstralBarrier(world, 0, 64, 0, keys) == null && DimensionUtilities.searches == 5, "a chunk is missing");
        check(DimensionUtilities.GetBlockingAstralBarrier(world, -20, 64, -20, keys) == null && DimensionUtilities.searches == 5, "away from it");
    }

    public static void errors() throws Exception {
        final java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        final java.io.DataOutputStream out = new java.io.DataOutputStream(bytes);
        out.writeInt(7);
        for (int machine = 0; machine < 3; machine++) {
            final java.io.ByteArrayOutputStream fields = new java.io.ByteArrayOutputStream();
            final java.io.DataOutputStream to = new java.io.DataOutputStream(fields);
            for (int k = 0; k < machine; k++) {
                to.writeUTF("f" + k);
                to.writeByte(k);
            }
            for (int value : new int[] {machine, 64, -machine, fields.size()}) out.writeInt(value);
            fields.writeTo(out);
        }
        NetworkManagerClient.read(bytes.toByteArray());
        check(NetworkManagerClient.SEEN.toString().equals("[7:0,64,0, 7:1,64,-1 f0=0, 7:2,64,-2 f0=0 f1=1]"), "machines: " + NetworkManagerClient.SEEN);
        check(NetworkManagerClient.ENDS.size() == 4, "four ends");
        for (Throwable end : NetworkManagerClient.ENDS) check(end.getStackTrace().length == 0, "no list of callers");
        // A packet cut in the middle of a number still fails as it did.
        boolean failed = false;
        try {
            NetworkManagerClient.read(new byte[] {0, 0, 0, 7, 0, 0, 0, 1, 0, 0});
        } catch (java.io.EOFException error) {
            failed = error.getStackTrace().length > 0;
        }
        check(failed, "a broken packet");

        final java.lang.reflect.Constructor<?> maker =
            Class.forName("com.akashic.thepatcher.module.sampler.LwjglColorCapabilityProbe").getDeclaredConstructor(ClassLoader.class);
        maker.setAccessible(true);
        for (boolean known : new boolean[] {false, true}) {
            org.lwjgl.opengl.GLContext.asked = 0;
            org.lwjgl.opengl.GLContext.answer = known ? new UnsupportedOperationException()
                : new IllegalStateException("No OpenGL context found in the current thread.");
            final Object probe = maker.newInstance(SteadyFramesGate.class.getClassLoader());
            final Method state = probe.getClass().getDeclaredMethod("state");
            state.setAccessible(true);
            for (int i = 0; i < 5; i++) check(state.invoke(probe).equals(known ? 3 : 2), "the same answer");
            check(org.lwjgl.opengl.GLContext.asked == (known ? 1 : 5), "asked again only while it can change");
        }

        final Throwable grid = new appeng.me.GridAccessException();
        check(grid.getStackTrace().length == 0 && grid.fillInStackTrace() == grid, "no network, without a list of callers");

        final ClassNode pet = new ClassNode();
        new ClassReader(bytes("net/minecraft/entity/passive/EntityTameable")).accept(pet, 0);
        int owners = 0;
        for (MethodNode method : pet.methods) {
            if (method.name.equals("func_70902_q") && method.desc.equals("()Lnet/minecraft/entity/EntityLivingBase;") || method.name.equals("func_152113_b")
                && method.desc.equals("()Ljava/lang/String;")) owners++;
        }
        check(owners == 2, "the owner of an animal: " + owners);

        final ClassNode rule = new ClassNode();
        new ClassReader(bytes("net/minecraft/world/GameRules$Value")).accept(rule, 0);
        int texts = 0, setters = 0;
        for (org.objectweb.asm.tree.FieldNode field : rule.fields) if (field.name.equals("field_82762_a") && field.desc.equals("Ljava/lang/String;")) texts++;
        for (MethodNode method : rule.methods) if (method.name.equals("func_82757_a") && method.desc.equals("(Ljava/lang/String;)V")) setters++;
        check(texts == 1 && setters == 1, "the rules of the game");
    }

    // Crafting

    /** A recipe of a mod: wants one kind of item, and at least so many of it in one slot. */
    private static class Heap implements IRecipe {
        final Item item;
        final int size;
        int asked;

        Heap(Item item, int size) {
            this.item = item;
            this.size = size;
        }

        @Override
        public boolean func_77569_a(InventoryCrafting grid, World world) {
            asked++;
            int full = 0;
            boolean fits = false;
            for (int i = 0; i < grid.func_70302_i_(); i++) {
                final ItemStack stack = grid.func_70301_a(i);
                if (stack == null) continue;
                full++;
                fits = stack.func_77973_b() == item && stack.field_77994_a >= size;
            }
            return full == 1 && fits;
        }

        @Override
        public ItemStack func_77572_b(InventoryCrafting grid) {
            return null;
        }

        @Override
        public int func_77570_a() {
            return 1;
        }

        @Override
        public ItemStack func_77571_b() {
            return null;
        }
    }

    private static IRecipe plain(List<IRecipe> recipes, InventoryCrafting grid) {
        for (IRecipe recipe : recipes) if (recipe.func_77569_a(grid, null)) return recipe;
        return null;
    }

    private static int asked;

    /** The loop of the game with what the mixin puts in it. */
    private static IRecipe ours(List<IRecipe> recipes, InventoryCrafting grid) {
        final RecipeLooks look = RecipeLooks.begin(grid, null);
        asked = 0;
        IRecipe found = null;
        for (int i = look.from(); i < recipes.size() && found == null; i++) {
            final IRecipe recipe = recipes.get(i);
            if (!look.asks(recipe)) continue;
            asked++;
            if (look.said(recipe, recipe.func_77569_a(grid, null))) found = recipe;
        }
        look.end(recipes.size());
        return found;
    }

    public static void recipes() {
        final Random random = new Random(11);
        final Item[] items = {new Item(), new Item(), new Item()};
        final Container none = new Container() {
            @Override
            public boolean func_75145_c(EntityPlayer player) {
                return true;
            }

            @Override
            public void func_75130_a(IInventory changed) {}
        };
        final List<IRecipe> recipes = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            final int width = 1 + random.nextInt(3), height = 1 + random.nextInt(3);
            final Object[] input = new Object[width * height];
            final ItemStack[] stacks = new ItemStack[input.length];
            final ArrayList<Object> loose = new ArrayList<>();
            for (int k = 0; k < input.length; k++) {
                if (random.nextInt(4) == 0) continue;
                stacks[k] = new ItemStack(items[random.nextInt(3)], 1, random.nextInt(3) == 0 ? 32767 : random.nextInt(2));
                input[k] = random.nextInt(3) == 0 ? new ArrayList<Object>(Arrays.asList(stacks[k], new ItemStack(items[0], 1, 1))) : stacks[k];
                loose.add(input[k]);
            }
            final List<ItemStack> list = new ArrayList<>();
            for (ItemStack stack : stacks) if (stack != null) list.add(stack);
            switch (random.nextInt(5)) {
                case 0: recipes.add(new ShapedRecipes(width, height, stacks, null)); break;
                case 1: if (!list.isEmpty()) recipes.add(new ShapelessRecipes(null, list)); break;
                case 2: recipes.add(new ShapedOreRecipe(width, height, input)); break;
                case 3: if (!loose.isEmpty()) recipes.add(new ShapelessOreRecipe(loose)); break;
                default: recipes.add(new Heap(items[random.nextInt(3)], 20 + random.nextInt(60)));
            }
        }
        // A recipe of a mod that goes through the list of Mekanism itself, with another grid.
        final InventoryCrafting single = new InventoryCrafting(none, 3, 3);
        single.func_70299_a(4, new ItemStack(items[0], 64, 0));
        final boolean[] inside = {false};
        final Heap nested = new Heap(items[0], 1000) {
            @Override
            public boolean func_77569_a(InventoryCrafting grid, World world) {
                if (!inside[0]) {
                    inside[0] = true;
                    RecipeUtils.getRecipeFromGrid(single, world);
                    inside[0] = false;
                }
                return super.func_77569_a(grid, world);
            }
        };
        recipes.add(recipes.size() / 2, nested);
        RecipeUtils.all = recipes;
        final CraftingStationContainer station = new CraftingStationContainer();
        station.recipes = recipes;

        // Recipes for nothing would take every empty grid.
        recipes.removeIf(recipe -> recipe.func_77569_a(new InventoryCrafting(none, 3, 3), null));

        int found = 0, again = 0;
        long plainly = 0, faster = 0;
        for (int round = 0; round < 6000; round++) {
            final int side = random.nextInt(6) == 0 ? 2 : random.nextInt(12) == 0 ? 5 : 3;
            final InventoryCrafting grid = new InventoryCrafting(none, side, side);
            final int full = random.nextInt(side * side + 1);
            for (int k = 0; k < full; k++) {
                final ItemStack stack = new ItemStack(items[random.nextInt(3)], 1 + random.nextInt(64), random.nextInt(2));
                if (random.nextInt(40) == 0) stack.field_77990_d = new NBTTagCompound();
                grid.func_70299_a(random.nextInt(side * side), stack);
            }
            for (int step = 0; step < 6; step++) {
                final IRecipe expected = plain(recipes, grid);
                check(ours(recipes, grid) == expected, "the same recipe, round " + round + " step " + step);
                check(RecipeUtils.getRecipeFromGrid(grid, null) == expected, "the loop of a mod, round " + round + " step " + step);
                station.craftMatrix = grid;
                final IRecipe there = station.look();
                check(there == expected || there != null && expected != null && there.func_77569_a(grid, null), "a loop with a last recipe");
                if (expected != null) found++;
                if (step > 0 && asked <= 1) again++;
                plainly += expected == null ? recipes.size() : recipes.indexOf(expected) + 1;
                faster += asked;
                // As when something is made, or, now and then, when something is put in or changed.
                for (int k = 0; k < side * side; k++) {
                    final ItemStack stack = grid.func_70301_a(k);
                    if (stack == null) continue;
                    if (random.nextInt(12) == 0) stack.field_77994_a += 5;
                    if (random.nextInt(40) == 0) stack.func_77964_b(1 - stack.func_77960_j());
                    if (--stack.field_77994_a <= 0) grid.func_70299_a(k, null);
                }
            }
        }
        check(found > 2000 && again > 5000, "tried both: " + found + " " + again);
        check(faster * 4 < plainly, "asks less: " + faster + " of " + plainly);

        // The loop of a mod leaves out what cannot fit.
        final Heap[] heaps = new Heap[50];
        final List<IRecipe> mixed = new ArrayList<>();
        final int[] misses = {0};
        for (int i = 0; i < heaps.length; i++) {
            mixed.add(heaps[i] = new Heap(items[2], 1000));
            mixed.add(new ShapelessRecipes(null, new ArrayList<ItemStack>(Arrays.asList(new ItemStack(items[2]), new ItemStack(items[2])))));
        }
        RecipeUtils.all = mixed;
        final InventoryCrafting one = new InventoryCrafting(none, 3, 3) {
            @Override
            public ItemStack func_70463_b(int column, int row) {
                misses[0]++;
                return super.func_70463_b(column, row);
            }
        };
        one.func_70299_a(0, new ItemStack(items[1]));
        check(RecipeUtils.getRecipeFromGrid(one, null) == null && misses[0] == 9, "the grid is read once: " + misses[0]);
        for (Heap heap : heaps) check(heap.asked == 1, "each recipe of a mod is asked");

        // A recipe that looks for another one in the middle.
        final InventoryCrafting outer = new InventoryCrafting(none, 3, 3), inner = new InventoryCrafting(none, 3, 3);
        outer.func_70299_a(0, new ItemStack(items[1], 64, 0));
        inner.func_70299_a(0, new ItemStack(items[2], 64, 0));
        final RecipeLooks first = RecipeLooks.begin(outer, null);
        check(RecipeLooks.begin(inner, null) != first, "each has its own");
        first.end(-1);
        // Another list of recipes for the same grid, a second later at most.
        final Heap heap = new Heap(items[1], 1);
        check(ours(new ArrayList<IRecipe>(Arrays.asList(heap)), outer) == heap, "found");
        final Heap other = new Heap(items[1], 1);
        check(ours(new ArrayList<IRecipe>(Arrays.asList(other)), outer) == other, "the new one");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
