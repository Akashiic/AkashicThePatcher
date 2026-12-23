import Reika.DragonAPI.Instantiable.Event.Client.EntityRenderEvent;
import Reika.DragonAPI.Instantiable.Event.Client.TileEntityRenderEvent;
import codechicken.lib.vec.Vector3;
import com.akashic.thepatcher.module.framecost.DrawStateTransformer;
import com.akashic.thepatcher.module.framecost.DrawStates;
import com.akashic.thepatcher.module.framecost.FrameCostTransformer;
import com.gtnewhorizons.angelica.api.tesr.TesrMeshCache;
import com.gtnewhorizons.angelica.glsm.GLSMRasterizer;
import com.gtnewhorizons.angelica.rendering.tesr.TesrBatchRenderer;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.RenderPartTransmitter;
import mekanism.common.multipart.PartUniversalCable;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Edits the real classes of Angelica 2.2.57 (each of its versions for newer Java too) and of the game, and runs renderers
 * that leave the faces inside out through the real RendererBatches and PipeContents, with the fixtures of beta.68.
 *
 *   RestoredFacesGate angelica.jar minecraft-srg.jar
 */
public final class RestoredFacesGate {

    private static final String PARTS = "com/gtnewhorizons/angelica/rendering/tesr/ModelPartBatcher";
    private static final String MESHES = "com/gtnewhorizons/angelica/rendering/tesr/TesrBatchRenderer";
    private static final String SOURCE = "net/coderbot/batchedentityrendering/impl/AngelicaBufferSource";
    private static final String FRAME = "net/minecraft/client/renderer/EntityRenderer";
    private static final int FRONT = 1028, BACK = 1029, CLOCKWISE = 2304, COUNTER_CLOCKWISE = 2305;

    public static void main(String[] args) throws Exception {
        final List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        Launch.classLoader = new LaunchClassLoader(path.toArray(new URL[0]));
        Launch.blackboard = new HashMap<>();
        Launch.classLoader.registerTransformer(FrameCostTransformer.class.getName());
        Thread.currentThread().setContextClassLoader(Launch.classLoader);
        try {
            final Class<?> gate = Class.forName(RestoredFacesGate.class.getName(), true, Launch.classLoader);
            gate.getMethod("classes", String.class, String.class).invoke(null, args[0], args[1]);
            gate.getMethod("renderers").invoke(null);
            gate.getMethod("cables").invoke(null);
            System.out.println("RESTORED_FACES_GATE PASS java " + System.getProperty("java.version"));
        } catch (InvocationTargetException e) {
            e.getCause().printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    public static void classes(String angelica, String minecraft) throws Exception {
        int edited = 0, sources = 0;
        try (JarFile jar = new JarFile(angelica)) {
            for (JarEntry entry : Collections.list(jar.entries())) {
                final String name = entry.getName().replaceFirst("^META-INF/versions/\\d+/", "");
                if (name.equals(PARTS + ".class") || name.equals(MESHES + ".class")) {
                    drawOpaque(read(jar, entry), name.startsWith(PARTS) ? PARTS : MESHES);
                    edited++;
                } else if (name.equals(SOURCE + ".class")) {
                    final MethodNode pause = method(node(read(jar, entry)), "pauseBatch", "()V");
                    check((pause.access & Opcodes.ACC_PUBLIC) != 0, "pauseBatch is public");
                    sources++;
                }
            }
            final DrawStateTransformer transformer = new DrawStateTransformer();
            final byte[] other = read(jar, jar.getJarEntry(SOURCE + ".class"));
            for (String name : new String[] {PARTS, MESHES, FRAME}) {
                check(transformer.transform(name, name.replace('/', '.'), other) == other, "another shape comes back untouched: " + name);
            }
            check(transformer.transform(SOURCE, SOURCE.replace('/', '.'), other) == other, "another class comes back untouched");
        }
        check(edited >= 2 && sources >= 1, edited + " classes and " + sources + " sources in Angelica");
        try (JarFile jar = new JarFile(minecraft)) {
            final byte[] frame = new DrawStateTransformer().transform(FRAME, FRAME.replace('/', '.'), read(jar, jar.getJarEntry(FRAME + ".class")));
            AbstractInsnNode first = method(node(frame), "func_78480_b", "(F)V").instructions.getFirst();
            while (first.getOpcode() < 0) first = first.getNext();
            check(first instanceof MethodInsnNode && "frame".equals(((MethodInsnNode) first).name), "the frame starts with DrawStates.frame");
        }
        System.out.println("CLASSES PASS " + edited + " of Angelica");
    }

    /** With the edits of beta.68 before it, as in the game: this.source.pauseBatch() right after the opaque draws. */
    private static void drawOpaque(byte[] bytes, String name) {
        final String dotted = name.replace('/', '.');
        // ASM 5, which the editors ask for, refuses the nests of the classes for Java 17: they go before the test.
        final ClassNode plain = node(bytes);
        plain.nestMembers = null;
        plain.nestHostClass = null;
        final ClassWriter writer = new ClassWriter(0);
        plain.accept(writer);
        final byte[] before = new FrameCostTransformer().transform(dotted, dotted, writer.toByteArray());
        final ClassNode node = node(new DrawStateTransformer().transform(dotted, dotted, before));
        int found = 0;
        for (AbstractInsnNode insn = method(node, "drawOpaque", "()V").instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof MethodInsnNode) || !"endBatchWithType".equals(((MethodInsnNode) insn).name)) continue;
            final FieldInsnNode source = (FieldInsnNode) code(code(insn));
            final MethodInsnNode pause = (MethodInsnNode) code(source);
            check(source.owner.equals(name) && node.fields.stream().anyMatch(f -> f.name.equals(source.name) && f.desc.equals(source.desc)),
                "field " + source.name + " of " + name);
            check(pause.owner.equals(SOURCE) && "pauseBatch".equals(pause.name), "the save is closed in " + name);
            found++;
        }
        check(found == 1, "one group of opaque draws in " + name);
    }

    public static void renderers() {
        final boolean[] fail = new boolean[1];
        final TileEntitySpecialRenderer tiles = new TileEntitySpecialRenderer() {
            @Override
            public void func_147500_a(TileEntity tile, double x, double y, double z, float partialTicks) {
                GLSMRasterizer.glCullFace(FRONT);
                if (fail[0]) throw new IllegalStateException();
            }
        };
        final Render entities = new Render() {
            @Override
            public void func_76986_a(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
                GLSMRasterizer.glFrontFace(CLOCKWISE);
                if (fail[0]) throw new IllegalStateException();
            }
        };
        for (int round = 0; round < 2; round++) {
            fail[0] = round == 1;
            run(() -> TileEntityRenderEvent.fire(tiles, null, 1, 2, 3, 0.5f), fail[0]);
            faces(BACK, COUNTER_CLOCKWISE, "after a block");
            run(() -> EntityRenderEvent.fire(entities, null, 1, 2, 3, 90, 0.5f), fail[0]);
            faces(BACK, COUNTER_CLOCKWISE, "after a creature");
        }
        check(DrawStates.repairs == 4, "repairs " + DrawStates.repairs);
        // One drawn inside another that turned the faces on purpose leaves them as they were for it.
        GLSMRasterizer.glFrontFace(CLOCKWISE);
        fail[0] = false;
        TileEntityRenderEvent.fire(tiles, null, 1, 2, 3, 0.5f);
        faces(BACK, CLOCKWISE, "inside another");
        DrawStates.frame();
        faces(BACK, COUNTER_CLOCKWISE, "at the start of a frame");
        check(DrawStates.repairs == 6, "repairs " + DrawStates.repairs);
        DrawStates.frame();
        check(DrawStates.repairs == 6, "nothing to repair");
        DrawStates.enabled = false;
        TileEntityRenderEvent.fire(tiles, null, 1, 2, 3, 0.5f);
        DrawStates.frame();
        faces(FRONT, COUNTER_CLOCKWISE, "with the switch");
        DrawStates.enabled = true;
        DrawStates.frame();
        System.out.println("RENDERERS PASS");
    }

    /** A cable whose mesh fails gives the state back all the same. */
    public static void cables() {
        MekanismRenderer.energyIcon = (IIcon) java.lang.reflect.Proxy.newProxyInstance(RestoredFacesGate.class.getClassLoader(),
            new Class<?>[] {IIcon.class}, (proxy, method, arguments) -> null);
        final PartUniversalCable cable = new PartUniversalCable() {
            @Override
            public ConnectionType getConnectionType(ForgeDirection side) {
                return ConnectionType.NORMAL;
            }
        };
        cable.currentPower = 1;
        TesrBatchRenderer.pass = true;
        TesrMeshCache.fail = true;
        final int depth = GL11.depth;
        run(() -> new RenderPartTransmitter().renderContents(cable, new Vector3()), true);
        check(GL11.depth == depth && GL11.state().endsWith("cull false " + BACK), "state after a failure: " + GL11.state());
        TesrMeshCache.fail = false;
        TesrBatchRenderer.pass = false;
        System.out.println("CABLES PASS");
    }

    private static void run(Runnable draw, boolean fails) {
        boolean failed = false;
        try {
            draw.run();
        } catch (IllegalStateException e) {
            failed = true;
        }
        check(failed == fails, "the exception reaches the caller");
    }

    private static void faces(int cull, int front, String when) {
        check(GLSMRasterizer.getPolygonState().getCullFaceMode() == cull && GLSMRasterizer.getPolygonState().getFrontFace() == front, "faces " + when);
    }

    private static AbstractInsnNode code(AbstractInsnNode insn) {
        do insn = insn.getNext(); while (insn.getOpcode() < 0);
        return insn;
    }

    private static ClassNode node(byte[] bytes) {
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static MethodNode method(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) if (method.name.equals(name) && method.desc.equals(desc)) return method;
        throw new AssertionError("missing " + name + desc + " in " + node.name);
    }

    private static byte[] read(JarFile jar, JarEntry entry) throws Exception {
        final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (InputStream in = jar.getInputStream(entry)) {
            final byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private RestoredFacesGate() {}
}
