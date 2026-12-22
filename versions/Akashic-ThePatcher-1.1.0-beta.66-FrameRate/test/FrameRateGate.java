import com.akashic.thepatcher.module.framerate.LazySprite;
import com.llamalad7.mixinextras.MixinExtrasBootstrap;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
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
 * Applies the beta.66 mixins, with Angelica's two animation mixins, to the real 1.7.10 classes, checks that each hook is
 * in place, and compares the catch-up of a hidden sprite with Angelica's tick-by-tick advance.
 *
 *   FrameRateGate patched.jar CLIENT|SERVER WITH_ANGELICA|WITHOUT_ANGELICA
 */
public final class FrameRateGate {

    private static final String CONFIG = "mixins.akashicframerate.json";
    private static IMixinTransformer transformer;
    private static MixinEnvironment environment;

    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(args[0])) {
            String configs = jar.getManifest().getMainAttributes().getValue("MixinConfigs");
            check(configs != null && Arrays.asList(configs.split(",")).contains(CONFIG), "manifest registration " + configs);
        }
        boolean client = args[1].equals("CLIENT");
        boolean angelica = args[2].equals("WITH_ANGELICA");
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
        if (angelica) Mixins.addConfiguration("mixins.gate.angelica.json");
        Mixins.addConfiguration(CONFIG);
        MixinBootstrap.addProxy();
        transformer = (IMixinTransformer) environment.getActiveTransformer();

        ClassNode move = node("net.minecraft.client.particle.EntityFX");
        check(has(move, "func_70091_d") == client, "EntityFX.moveEntity override");
        hook("net.minecraft.client.renderer.RenderGlobal", "func_147589_a", "akashic$beginOcclusion", client);
        hook("net.minecraft.client.renderer.RenderGlobal", "func_147589_a", "akashic$endOcclusion", client);
        hook("net.minecraft.client.renderer.entity.RenderManager", "func_147937_a", "akashic$skipCovered", client);
        hook("net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher", "func_147544_a", "akashic$skipCovered", client);
        check(has(node("net.minecraft.entity.Entity"), "akashic$occlusion") == client, "Entity state");
        check(has(node("net.minecraft.tileentity.TileEntity"), "akashic$occlusion") == client, "TileEntity state");
        hook("net.minecraft.client.renderer.texture.TextureMap", "func_110571_b", "akashic$stitchedAgain", client);
        hook("net.minecraft.client.renderer.texture.TextureMap", "func_94248_c", "akashic$onlySeenSprites", client && angelica);
        if (client && angelica) {
            hook("net.minecraft.client.renderer.texture.TextureAtlasSprite", "angelica$markNeedsAnimationUpdate",
                "akashic$queueWhenSeen", true);
            catchUp();
        }
        System.out.println("FRAMERATE_GATE PASS " + args[1] + " " + args[2] + " java " + System.getProperty("java.version"));
    }

    /** A hidden sprite that catches up in one step must be where Angelica's advance of each tick leaves it. */
    private static void catchUp() throws Exception {
        Loader loader = new Loader();
        Class<?> sprite = loader.loadClass("net.minecraft.client.renderer.texture.TextureAtlasSprite");
        Class<?> section = loader.loadClass("net.minecraft.client.resources.data.AnimationMetadataSection");
        Class<?> frame = loader.loadClass("net.minecraft.client.resources.data.AnimationFrame");
        Class<?> lazy = loader.loadClass(LazySprite.class.getName());
        Class<?> owner = loader.loadClass("com.akashic.thepatcher.module.framerate.LazyAnimations");
        Method adopt = lazy.getMethod("akashic$adopt", owner, int.class);
        Method catchUp = lazy.getMethod("akashic$catchUp", int.class);
        Method dryRun = null;
        for (Method m : sprite.getDeclaredMethods()) if (m.getName().contains("advanceFramesDryRun")) dryRun = m;
        dryRun.setAccessible(true);
        Constructor<?> make = sprite.getDeclaredConstructor(String.class);
        make.setAccessible(true);
        Random random = new Random(65);
        int compared = 0;
        for (int round = 0; round < 400; round++) {
            int images = 1 + random.nextInt(40);
            List<Object> frames = new ArrayList<>();
            int listed = 1 + random.nextInt(50); // the game always lists the frames when it loads a sprite
            for (int i = 0; i < listed; i++) {
                int time = random.nextInt(8);
                frames.add(time == 0 ? frame.getConstructor(int.class).newInstance(random.nextInt(images))
                    : frame.getConstructor(int.class, int.class).newInstance(random.nextInt(images), time - 1));
            }
            Object animation = section.getConstructor(List.class, int.class, int.class, int.class)
                .newInstance(frames, 16, 16, 1 + random.nextInt(5));
            Object[] pair = new Object[2];
            for (int i = 0; i < 2; i++) {
                pair[i] = make.newInstance("gate");
                field(sprite, "field_110982_k").set(pair[i], animation);
                field(sprite, "field_110976_a").set(pair[i], new ArrayList<Object>(java.util.Collections.nCopies(images, new int[0][])));
            }
            int tick = random.nextInt(1000);
            adopt.invoke(pair[0], null, tick);
            for (int step = 0; step < 12; step++) {
                int hidden = random.nextInt(random.nextInt(4) == 0 ? 5000 : 60);
                tick += hidden + 1;
                catchUp.invoke(pair[0], tick);
                dryRun.invoke(pair[0]); // the visible tick itself; it advances the counters the same way
                for (int i = 0; i <= hidden; i++) dryRun.invoke(pair[1]);
                for (String name : new String[] { "field_110973_g", "field_110983_h" }) {
                    Object a = field(sprite, name).get(pair[0]);
                    Object b = field(sprite, name).get(pair[1]);
                    check(a.equals(b), "sprite out of step after " + hidden + " hidden ticks: " + name + " " + a + " != " + b);
                }
                compared++;
            }
        }
        System.out.println("CATCH_UP PASS " + compared + " comparisons");
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    /** Defines the game and patcher classes itself, the game ones after Mixin. */
    private static final class Loader extends ClassLoader {

        Loader() {
            super(FrameRateGate.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            boolean game = name.startsWith("net.minecraft.") && !name.startsWith("net.minecraft.launchwrapper.");
            if (!game && !name.startsWith("com.akashic.") && !name.startsWith("com.gtnewhorizons.")) return super.loadClass(name, resolve);
            synchronized (getClassLoadingLock(name)) {
                Class<?> known = findLoadedClass(name);
                if (known != null) return known;
                byte[] data;
                try {
                    data = game ? bytes(name) : raw(name);
                } catch (Exception e) {
                    throw new ClassNotFoundException(name, e);
                }
                return defineClass(name, data, 0, data.length);
            }
        }
    }

    private static byte[] raw(String name) throws Exception {
        try (InputStream in = FrameRateGate.class.getClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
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

    private FrameRateGate() {}
}
