import com.llamalad7.mixinextras.MixinExtrasBootstrap;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.jar.JarFile;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

/**
 * Applies the beta.67 mixins to the real 1.7.10 classes and checks that each hook is in place. Then runs the transformer
 * on classes with the names and shapes of the seven it edits (test/fixtures) and calls them.
 *
 *   DimensionSwitchGate patched.jar CLIENT|SERVER
 */
public final class DimensionSwitchGate {

    private static final String CONFIG = "mixins.akashicdimensionswitch.json";
    private static IMixinTransformer transformer;
    private static MixinEnvironment environment;

    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(args[0])) {
            String configs = jar.getManifest().getMainAttributes().getValue("MixinConfigs");
            check(configs != null && Arrays.asList(configs.split(",")).contains(CONFIG), "manifest registration " + configs);
        }
        boolean client = args[1].equals("CLIENT");
        List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        Launch.classLoader = new LaunchClassLoader(path.toArray(new URL[0]));
        Launch.blackboard = new HashMap<>();
        Method start = MixinBootstrap.class.getDeclaredMethod("start");
        start.setAccessible(true);
        start.invoke(null);
        MixinExtrasBootstrap.init();
        environment = MixinEnvironment.getDefaultEnvironment().setSide(MixinEnvironment.Side.valueOf(args[1]));
        Method gotoPhase = MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class);
        gotoPhase.setAccessible(true);
        gotoPhase.invoke(null, MixinEnvironment.Phase.DEFAULT);
        Mixins.addConfiguration(CONFIG);
        MixinBootstrap.addProxy();
        transformer = (IMixinTransformer) environment.getActiveTransformer();

        hook("net.minecraft.client.Minecraft", "func_71411_J", "akashic$countFrame", client);
        hook("net.minecraft.client.Minecraft", "func_71353_a", "akashic$worldChanged", client);
        hook("net.minecraft.network.NetworkManager", "func_74428_b", "akashic$paceChunks", client);
        check(has(node("net.minecraft.client.multiplayer.ChunkProviderClient"), "akashic$forgetChunks") == client, "old chunks");
        hook("net.minecraft.world.chunk.Chunk", "func_76590_a", "akashic$heightsFromIds", client);
        hook("net.minecraft.world.chunk.storage.ExtendedBlockStorage", "func_76672_e", "akashic$countFromIds", client);
        hook("net.minecraft.command.CommandTime", "<init>", "akashic$created", true);
        for (String method : new String[] {"func_71515_b", "func_71552_a", "func_71553_b"}) {
            hook("net.minecraft.command.CommandTime", method, method.equals("func_71515_b") ? "akashic$markCommand" : "akashic$markChange", true);
        }
        check(calls(node("net.minecraft.command.CommandTime"), "TimeCommandCheck", "enter") == 2, "CommandTime marks");
        transformer(client);
        System.out.println("DIMENSION_SWITCH_GATE PASS " + args[1] + " java " + System.getProperty("java.version"));
    }

    private static int calls(ClassNode node, String owner, String name) {
        int calls = 0;
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext()) {
                if (i instanceof MethodInsnNode && ((MethodInsnNode) i).owner.endsWith("/" + owner) && ((MethodInsnNode) i).name.equals(name)) calls++;
            }
        }
        return calls;
    }

    /** Each edited class loads under -Xverify:all and has its call; a class of another shape comes back untouched. */
    private static void transformer(boolean client) throws Exception {
        String[][] edits = {
            {"br.com.redeakashic.cinematic.client.TransitionTheme", "DimensionSwitch", "loadingScreenWait", "1"},
            {"micdoodle8.mods.galacticraft.core.util.JavaUtil", "TimeCommandCheck", "cannotBeCaller", "1"},
            {"journeymap.client.JourneymapClient", "MapSettings", "keep", "1"},
            {"dev.ftb.mods.ftbchunks.client.map.MapRegionData", "MapWrites", "permits", "1"},
            {"com.seibel.distanthorizons.core.util.threading.MiraiRuntimeGovernor", "DistantTerrain", "limit", "2"},
            {"com.akashiic.bellow.storage.DeepDataManager", "ChunkSweep", "withTiles", "1"},
            {"Reika.DragonAPI.Libraries.IO.ReikaTextureHelper", "ImagePixels", "fast", "2"},
        };
        java.lang.reflect.Constructor<?> make = Class.forName(
            "com.akashic.thepatcher.module.dimensionswitch.DimensionSwitchTransformer").getConstructor();
        final net.minecraft.launchwrapper.IClassTransformer edit = (net.minecraft.launchwrapper.IClassTransformer) make.newInstance();
        final java.util.Map<String, byte[]> edited = new HashMap<>();
        for (String[] e : edits) {
            byte[] before = raw(e[0]);
            byte[] after = edit.transform(e[0], e[0], before);
            boolean expected = client || e[0].contains("galacticraft");
            ClassNode node = new ClassNode();
            new ClassReader(after).accept(node, 0);
            check(calls(node, e[1], e[2]) == (expected ? Integer.parseInt(e[3]) : 0), e[0] + " calls");
            check(expected || after == before, e[0] + " left alone");
            edited.put(e[0], after);
            byte[] other = raw("java.lang.Object");
            check(edit.transform(e[0], e[0], other) == other, e[0] + " of another shape left alone");
        }
        ClassLoader loader = new ClassLoader(DimensionSwitchGate.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                byte[] data = edited.get(name);
                Class<?> known = findLoadedClass(name);
                return known != null ? known : data != null ? defineClass(name, data, 0, data.length) : super.loadClass(name, resolve);
            }
        };
        for (String[] e : edits) Class.forName(e[0], true, loader);
        Object util = loader.loadClass(edits[1][0]).getConstructor().newInstance();
        Method check = util.getClass().getMethod("isCalledBy", Class.class);
        check((Boolean) check.invoke(util, String.class), "the original check still runs for other classes");
        if (client) {
            java.util.concurrent.Semaphore permits = (java.util.concurrent.Semaphore) loader.loadClass(edits[3][0]).getField("WRITE_PERMITS").get(null);
            check(permits.availablePermits() == 16, "map writes that can wait");
            // Leaving a world with more regions than turns, while the thread that frees them is stuck: it ends anyway.
            for (int region = 0; region < 18; region++) {
                permits.acquire();
            }
            check(permits.availablePermits() == -2, "map writes over the limit");
            permits.release(18);
            check(permits.availablePermits() == 16, "map writes done");
        }
        if (client) images(loader.loadClass(edits[6][0]).getMethod("bind", java.awt.image.BufferedImage.class));
        System.out.println("TRANSFORMER PASS " + edits.length + " classes");
    }

    /** Pictures of every kind that ImageIO can return, as they reach the binder and as Java reads them. */
    private static void images(Method read) throws Exception {
        java.util.Random random = new java.util.Random(67);
        java.awt.color.ColorSpace rgb = java.awt.color.ColorSpace.getInstance(java.awt.color.ColorSpace.CS_sRGB);
        java.awt.color.ColorSpace gray = java.awt.color.ColorSpace.getInstance(java.awt.color.ColorSpace.CS_GRAY);
        List<java.awt.image.BufferedImage> images = new ArrayList<>();
        for (int type = 1; type <= 13; type++) images.add(new java.awt.image.BufferedImage(37, 29, type));
        for (int[] bands : new int[][] {{0, 1, 2}, {2, 1, 0}, {0, 1, 2, 3}, {3, 2, 1, 0}, {0}, {0, 1}}) {
            boolean alpha = bands.length % 2 == 0;
            java.awt.image.WritableRaster raster = java.awt.image.Raster.createInterleavedRaster(0, 37, 29,
                37 * bands.length, bands.length, bands, null);
            images.add(new java.awt.image.BufferedImage(new java.awt.image.ComponentColorModel(bands.length < 3 ? gray : rgb,
                alpha, false, alpha ? 3 : 1, 0), raster, false, null));
        }
        for (int size : new int[] {256, 200}) {
            byte[][] palette = new byte[4][size];
            for (byte[] channel : palette) random.nextBytes(channel);
            images.add(new java.awt.image.BufferedImage(37, 29, 13, new java.awt.image.IndexColorModel(8, size,
                palette[0], palette[1], palette[2], palette[3])));
        }
        for (java.awt.image.BufferedImage image : images) {
            for (int y = 0; y < 29; y++) for (int x = 0; x < 37; x++) image.setRGB(x, y, random.nextInt());
            java.awt.image.BufferedImage fast = (java.awt.image.BufferedImage) read.invoke(null, image);
            check(fast != image, "wrapped");
            int[] wanted = image.getRGB(3, 2, 31, 25, null, 5, 40);
            check(java.util.Arrays.equals(fast.getRGB(3, 2, 31, 25, null, 5, 40), wanted), "pixels of " + image);
            check(java.util.Arrays.equals(fast.getRGB(3, 2, 31, 25, new int[wanted.length], 5, 40), wanted), "again " + image);
            java.awt.image.BufferedImage part = image.getSubimage(5, 3, 20, 17);
            check(read.invoke(null, part) == part, "a part stays as it is");
        }
        System.out.println("IMAGES PASS " + images.size() + " kinds");
    }

    private static byte[] raw(String name) throws Exception {
        try (InputStream in = ClassLoader.getSystemClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
            if (in == null) throw new ClassNotFoundException(name);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    private static byte[] bytes(String name) throws Exception {
        return transformer.transformClass(environment, name, raw(name));
    }

    private static ClassNode node(String name) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(bytes(name)).accept(node, 0);
        return node;
    }

    private static boolean has(ClassNode node, String method) {
        for (MethodNode m : node.methods) if (m.name.equals(method)) return true;
        return false;
    }

    private static void hook(String type, String method, String handler, boolean expected) throws Exception {
        boolean found = false;
        for (MethodNode m : node(type).methods) {
            if (!m.name.equals(method)) continue;
            for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext()) {
                if (i instanceof MethodInsnNode && ((MethodInsnNode) i).name.endsWith(handler)) found = true;
            }
        }
        check(found == expected, type + "." + method + " " + handler + " expected " + expected);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private DimensionSwitchGate() {}
}
