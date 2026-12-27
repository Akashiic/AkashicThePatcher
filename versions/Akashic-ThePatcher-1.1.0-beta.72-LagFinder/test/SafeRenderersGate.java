import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.akashic.thepatcher.module.meshing.SafeRendererTransformer;

import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** The real transformer on small classes with the names and members of block renderers of the pack. */
public final class SafeRenderersGate implements Opcodes {

    private static final String SAFE = "com/gtnewhorizons/angelica/api/ThreadSafeISBRH";
    private static final String BLOCK = "net/minecraft/block/Block";
    private static final String BLOCKS = "net/minecraft/client/renderer/RenderBlocks";
    private static final String WORLD = "net/minecraft/world/IBlockAccess";
    private static final String DRAW = "(L" + WORLD + ";IIIL" + BLOCK + ";IL" + BLOCKS + ";)Z";

    /** One instance for all threads; one for each thread; one with a locked method; a helper with a locked method. */
    private static final String SHARED = "DelirusCrux/Netherlicious/Client/Render/Block/Chest/BarrelRenderer";
    private static final String OWN = "DelirusCrux/Netherlicious/Client/Render/Block/ShroomStalkRenderer";
    private static final String OWN_PARENT = "DelirusCrux/Netherlicious/Client/Render/Block/ShroomFruitRenderer";
    private static final String LOCKED = "thaumcraft/client/renderers/block/BlockWoodenDeviceRenderer";
    private static final String LOCKED_PARENT = "thaumcraft/client/renderers/block/BlockRenderer";

    private static final SafeRendererTransformer TRANSFORMER = new SafeRendererTransformer();

    public static void main(String[] args) throws Exception {
        clear();
        registers();
        marks();
        refuses();
        switches();
        System.out.println("BETA72_SAFE_RENDERERS PASS");
    }

    private static void registers() {
        List<String> names = new ArrayList<String>();
        SafeRendererTransformer.register(names);
        check(names.equals(Arrays.asList(SafeRendererTransformer.class.getName())), "registered: " + names);
        System.setProperty(SafeRendererTransformer.DISABLE, "true");
        SafeRendererTransformer.register(names);
        check(names.size() == 1, "registered although switched off");
        clear();
    }

    private static void marks() throws Exception {
        Loader loader = new Loader();
        loader.add(SHARED, changed(SHARED, renderer(SHARED, "java/lang/Object")));
        loader.add(OWN_PARENT, renderer(OWN_PARENT, "java/lang/Object"));
        loader.add(OWN, changed(OWN, renderer(OWN, OWN_PARENT, "random")));
        loader.add(LOCKED_PARENT, renderer(LOCKED_PARENT, "java/lang/Object"));
        loader.add(LOCKED, changed(LOCKED, renderer(LOCKED, LOCKED_PARENT)));

        check(Boolean.FALSE.equals(perThread(loader, SHARED)), "perThread of " + SHARED);
        check(Boolean.TRUE.equals(perThread(loader, OWN)), "perThread of " + OWN);
        check(Boolean.FALSE.equals(perThread(loader, LOCKED)), "perThread of " + LOCKED);
        check(!locked(loader, SHARED) && !locked(loader, OWN) && locked(loader, LOCKED), "locks");
        loader.loadClass(OWN.replace('/', '.')).getDeclaredConstructor().newInstance();

        // Made by a mixin that ran before: the members are not counted.
        changed(SHARED, renderer(SHARED, "java/lang/Object", "mod$cache"));
        // Already marked, by the mod or by Angelica: a second annotation would break the class.
        byte[] marked = changed(SHARED, renderer(SHARED, "java/lang/Object"));
        same(SHARED, marked, "already marked");
    }

    private static void refuses() {
        same(SHARED, renderer(SHARED, "java/lang/Object", "cache"), "a new field");
        same(SHARED, renderer(SHARED, "java/lang/Thread"), "another parent");
        same(OWN, renderer(OWN, OWN_PARENT), "a missing field");
        same(OWN, renderer(OWN, OWN_PARENT, "seed"), "a renamed field");
        same(SHARED, renderer(SHARED, "java/lang/Object", "=writes"), "state written while drawing");
        same("some/mod/OtherRenderer", renderer("some/mod/OtherRenderer", "java/lang/Object"), "a class not listed");
        same(SHARED, new byte[] {1, 2, 3}, "no class at all");
        check(TRANSFORMER.transform("x", "x", null) == null, "no bytes");
    }

    private static void switches() {
        byte[] shared = renderer(SHARED, "java/lang/Object");
        byte[] locked = renderer(LOCKED, LOCKED_PARENT);
        System.setProperty(SafeRendererTransformer.DISABLE, "true");
        same(SHARED, shared, "all off");
        clear();
        System.setProperty(SafeRendererTransformer.SKIP, "thaumcraft, barrelrenderer");
        same(SHARED, shared, "off by class name");
        same(LOCKED, locked, "off by mod name");
        System.setProperty(SafeRendererTransformer.SKIP, "thaumcraft");
        changed(SHARED, shared);
        clear();
        changed(LOCKED, locked);
    }

    private static void clear() {
        System.clearProperty(SafeRendererTransformer.DISABLE);
        System.clearProperty(SafeRendererTransformer.SKIP);
    }

    private static byte[] changed(String name, byte[] bytes) {
        String dotted = name.replace('/', '.');
        byte[] result = TRANSFORMER.transform(dotted, dotted, bytes);
        check(result != bytes, dotted + " was not changed");
        return result;
    }

    private static void same(String name, byte[] bytes, String why) {
        String dotted = name.replace('/', '.');
        check(TRANSFORMER.transform(dotted, dotted, bytes) == bytes, dotted + " was changed: " + why);
    }

    private static void check(boolean right, String what) {
        if (!right) {
            throw new AssertionError(what);
        }
    }

    /** As Angelica reads it: from the exact class of the renderer. */
    private static Object perThread(Loader loader, String name) throws Exception {
        Class<?> type = loader.loadClass(name.replace('/', '.'));
        for (Annotation annotation : type.getDeclaredAnnotations()) {
            if (annotation.annotationType().getName().equals(SAFE.replace('/', '.'))) {
                Method perThread = annotation.annotationType().getMethod("perThread");
                perThread.setAccessible(true);
                return perThread.invoke(annotation);
            }
        }
        return null;
    }

    private static boolean locked(Loader loader, String name) throws Exception {
        for (Method method : loader.loadClass(name.replace('/', '.')).getDeclaredMethods()) {
            if (method.getName().equals("renderWorldBlock")) {
                return Modifier.isSynchronized(method.getModifiers());
            }
        }
        throw new AssertionError("no renderWorldBlock in " + name);
    }

    private static byte[] renderer(String name, String parent, String... fields) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(V1_6, ACC_PUBLIC | ACC_SUPER, name, null, parent, null);
        boolean writes = false;
        for (String field : fields) {
            if (field.equals("=writes")) {
                writes = true;
            } else {
                FieldVisitor visitor = writer.visitField(ACC_PRIVATE | ACC_FINAL, field, "Ljava/util/Random;", null, null);
                visitor.visitEnd();
            }
        }
        MethodVisitor made = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        made.visitCode();
        made.visitVarInsn(ALOAD, 0);
        made.visitMethodInsn(INVOKESPECIAL, parent, "<init>", "()V", false);
        made.visitInsn(RETURN);
        made.visitMaxs(1, 1);
        made.visitEnd();
        // The renderer with state inherits two of the four methods.
        if (!parent.equals(OWN_PARENT)) {
            method(writer, "renderInventoryBlock", "(L" + BLOCK + ";IIL" + BLOCKS + ";)V", 5, RETURN, null);
            method(writer, "shouldRender3DInInventory", "(I)Z", 2, IRETURN, null);
        }
        method(writer, "renderWorldBlock", DRAW, 8, IRETURN, writes ? name : null);
        method(writer, "getRenderId", "()I", 1, IRETURN, null);
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static void method(ClassWriter writer, String name, String type, int locals, int exit, String written) {
        MethodVisitor code = writer.visitMethod(ACC_PUBLIC, name, type, null, null);
        code.visitCode();
        if (written != null) {
            code.visitInsn(ICONST_1);
            code.visitFieldInsn(PUTSTATIC, written, "state", "I");
        }
        if (exit == IRETURN) {
            code.visitInsn(ICONST_1);
        }
        code.visitInsn(exit);
        code.visitMaxs(1, locals);
        code.visitEnd();
    }

    /** Asks its own classes first, so that a jar of the game on the class path does not matter. */
    private static final class Loader extends ClassLoader {
        private final Map<String, byte[]> classes = new HashMap<String, byte[]>();

        Loader() {
            super(SafeRenderersGate.class.getClassLoader());
            add(BLOCK, empty(BLOCK, ACC_PUBLIC | ACC_SUPER));
            add(BLOCKS, empty(BLOCKS, ACC_PUBLIC | ACC_SUPER));
            add(WORLD, empty(WORLD, ACC_PUBLIC | ACC_INTERFACE | ACC_ABSTRACT));
            add(SAFE, annotation());
        }

        void add(String name, byte[] bytes) {
            classes.put(name.replace('/', '.'), bytes);
        }

        @Override
        protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            byte[] bytes = classes.get(name);
            if (bytes == null) {
                return super.loadClass(name, resolve);
            }
            Class<?> loaded = findLoadedClass(name);
            return loaded != null ? loaded : defineClass(name, bytes, 0, bytes.length);
        }

        private static byte[] empty(String name, int access) {
            ClassWriter writer = new ClassWriter(0);
            writer.visit(V1_6, access, name, null, "java/lang/Object", null);
            writer.visitEnd();
            return writer.toByteArray();
        }

        private static byte[] annotation() {
            ClassWriter writer = new ClassWriter(0);
            writer.visit(V1_6, ACC_PUBLIC | ACC_INTERFACE | ACC_ABSTRACT | ACC_ANNOTATION, SAFE, null, "java/lang/Object",
                new String[] {"java/lang/annotation/Annotation"});
            AnnotationVisitor kept = writer.visitAnnotation("Ljava/lang/annotation/Retention;", true);
            kept.visitEnum("value", "Ljava/lang/annotation/RetentionPolicy;", "RUNTIME");
            kept.visitEnd();
            writer.visitMethod(ACC_PUBLIC | ACC_ABSTRACT, "perThread", "()Z", null, null).visitEnd();
            writer.visitEnd();
            return writer.toByteArray();
        }
    }
}
