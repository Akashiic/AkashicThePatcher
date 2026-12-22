package com.akashic.thepatcher.module.startupspeed;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import java.util.function.Function;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import com.akashic.thepatcher.util.BundleLog;

/**
 * URLClassLoader asks every JAR on its class path, in order, whether it has a file: about 300 lookups per class with this
 * pack, twice per class, and all of them for a file that does not exist. This remembers which JAR is the first with each
 * name, so only that one is asked.
 *
 * LaunchClassLoader's private URLClassPath is replaced by a subclass that forwards every public method to the original
 * object, except findResource(String, boolean), which goes through the index. The original object still opens the JARs
 * and builds the URLs. JARs added later are indexed at the next lookup; anything that is not a plain JAR (a folder, a
 * remote URL) is asked as before, in its place in the order. A hint that turns out wrong falls back to the full search.
 *
 * Java 9+ only, and only when java.base is open to the game as lwjgl3ify needs it; otherwise nothing changes.
 * Kill-switch: -Dakashic.classPathIndex.disable=true. Self check: -Dakashic.classPathIndex.verify=true.
 */
final class ClassPathIndex implements Function<String, Object> {

    static final String DISABLE = "akashic.classPathIndex.disable";
    static final String VERIFY = "akashic.classPathIndex.verify";
    private static final String UCP = "jdk.internal.loader.URLClassPath";
    private static final String SUBCLASS = "jdk/internal/loader/AkashicURLClassPath";

    private final Object original;
    private final Method getLoader;
    private final Method fullSearch;
    private final Method loaderFind;
    private final Method loaderJar;
    private final Class<?> jarLoader;
    private final boolean verify = Boolean.getBoolean(VERIFY);

    // Guarded by this. Position in loaders + 1 of the first JAR with a name of this hash; 0 is an empty slot.
    private long[] keys = new long[1 << 19];
    private int[] values = new int[1 << 19];
    private int size;
    private final List<Object> loaders = new ArrayList<Object>();
    private int[] unindexed = new int[0];

    private ClassPathIndex(Object original, Class<?> ucp) throws ReflectiveOperationException {
        this.original = original;
        getLoader = open(ucp.getDeclaredMethod("getLoader", int.class));
        fullSearch = open(ucp.getDeclaredMethod("findResource", String.class, boolean.class));
        final Class<?> loader = Class.forName(UCP + "$Loader", false, null);
        jarLoader = Class.forName(UCP + "$JarLoader", false, null);
        loaderFind = open(loader.getDeclaredMethod("findResource", String.class, boolean.class));
        loaderJar = open(jarLoader.getDeclaredMethod("getJarFile"));
    }

    private static Method open(Method method) {
        method.setAccessible(true);
        return method;
    }

    static String install(URLClassLoader target) {
        if (Boolean.getBoolean(DISABLE)) {
            return "disabled";
        }
        if (System.getProperty("java.version", "1.").startsWith("1.")) {
            return "not needed on Java 8";
        }
        try {
            final Field field = URLClassLoader.class.getDeclaredField("ucp");
            field.setAccessible(true);
            final Object original = field.get(target);
            final Class<?> ucp = Class.forName(UCP, false, null);
            if (original.getClass() != ucp) {
                return "skipped, class path is a " + original.getClass().getName();
            }
            final ClassPathIndex index = new ClassPathIndex(original, ucp);
            index.extend();
            final Class<?> subclass = define(ucp);
            field.set(target, subclass.getConstructor(ucp, Function.class).newInstance(original, index));
            return "on, " + index.loaders.size() + " entries, " + index.size + " names";
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable unsupported) {
            return "not available (" + unsupported + ")";
        }
    }

    /** What the subclass calls for findResource(name, true). */
    @Override
    public Object apply(String name) {
        try {
            final Object found = lookup(name);
            if (verify) {
                final Object expected = fullSearch.invoke(original, name, Boolean.TRUE);
                if (!String.valueOf(expected).equals(String.valueOf(found))) {
                    BundleLog.info("Class path index MISMATCH " + name + ": " + found + " instead of " + expected + ".");
                    return expected;
                }
            }
            return found;
        } catch (ReflectiveOperationException | RuntimeException error) {
            try {
                return fullSearch.invoke(original, name, Boolean.TRUE);
            } catch (ReflectiveOperationException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
    }

    private Object lookup(String name) throws ReflectiveOperationException {
        final int hint;
        final int[] ask;
        final Object[] askLoaders;
        final Object hinted;
        synchronized (this) {
            extend();
            hint = name.isEmpty() ? 0 : get(hash(name, name.length()));
            ask = unindexed;
            askLoaders = new Object[ask.length];
            for (int i = 0; i < ask.length; i++) {
                askLoaders[i] = loaders.get(ask[i]);
            }
            hinted = hint == 0 ? null : loaders.get(hint - 1);
        }
        for (int i = 0; i < ask.length; i++) {
            if (hinted != null && ask[i] > hint - 1) {
                break;
            }
            final Object url = loaderFind.invoke(askLoaders[i], name, Boolean.TRUE);
            if (url != null) {
                return url;
            }
        }
        if (hinted == null) {
            return name.isEmpty() ? fullSearch.invoke(original, name, Boolean.TRUE) : null;
        }
        final Object url = loaderFind.invoke(hinted, name, Boolean.TRUE);
        return url != null ? url : fullSearch.invoke(original, name, Boolean.TRUE);
    }

    /** Indexes the class path entries opened since the last call. */
    private synchronized void extend() throws ReflectiveOperationException {
        for (Object loader; (loader = getLoader.invoke(original, loaders.size())) != null;) {
            final int position = loaders.size();
            loaders.add(loader);
            final JarFile jar = loader.getClass() == jarLoader ? (JarFile) loaderJar.invoke(loader) : null;
            if (jar == null) {
                unindexed = Arrays.copyOf(unindexed, unindexed.length + 1);
                unindexed[unindexed.length - 1] = position;
                continue;
            }
            for (Enumeration<JarEntry> entries = jar.entries(); entries.hasMoreElements();) {
                add(entries.nextElement().getName(), position + 1);
            }
        }
    }

    private void add(String name, int value) {
        final int length = name.length();
        put(hash(name, length), value);
        if (length > 1 && name.charAt(length - 1) == '/') {
            put(hash(name, length - 1), value); // ZipFile.getEntry("a/b") also finds the folder "a/b/"
        }
        if (name.startsWith("META-INF/versions/")) { // multi-release JAR: also answers to the name without the prefix
            final int slash = name.indexOf('/', 18);
            if (slash > 0 && slash + 1 < length) {
                add(name.substring(slash + 1), value);
            }
        }
    }

    private static long hash(String name, int length) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < length; i++) {
            h = (h ^ name.charAt(i)) * 0x100000001b3L;
            h ^= h >>> 29;
        }
        return h;
    }

    private int get(long key) {
        final int mask = keys.length - 1;
        for (int i = (int) (key ^ key >>> 32) & mask; values[i] != 0; i = i + 1 & mask) {
            if (keys[i] == key) {
                return values[i];
            }
        }
        return 0;
    }

    private void put(long key, int value) {
        if (size * 2 >= keys.length) {
            final long[] oldKeys = keys;
            final int[] oldValues = values;
            keys = new long[oldKeys.length * 2];
            values = new int[oldKeys.length * 2];
            size = 0;
            for (int i = 0; i < oldKeys.length; i++) {
                if (oldValues[i] != 0) {
                    put(oldKeys[i], oldValues[i]);
                }
            }
        }
        final int mask = keys.length - 1;
        int i = (int) (key ^ key >>> 32) & mask;
        while (values[i] != 0) {
            if (keys[i] == key) {
                return; // an earlier JAR has it
            }
            i = i + 1 & mask;
        }
        keys[i] = key;
        values[i] = value;
        size++;
    }

    /**
     * class AkashicURLClassPath extends URLClassPath: public methods forward to the original object, except
     * findResource(String, boolean) which calls the function.
     */
    private static Class<?> define(Class<?> ucp) throws ReflectiveOperationException {
        final String parent = Type.getInternalName(ucp);
        final String parentDesc = Type.getDescriptor(ucp);
        final String function = "java/util/function/Function";
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SUPER, SUBCLASS, null, parent, null);
        final FieldVisitor o = writer.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "original", parentDesc, null, null);
        o.visitEnd();
        final FieldVisitor f = writer.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "find", "L" + function + ";", null, null);
        f.visitEnd();

        ucp.getConstructor(URL[].class, java.security.AccessControlContext.class);
        MethodVisitor m = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(" + parentDesc + "L" + function + ";)V", null, null);
        m.visitCode();
        m.visitVarInsn(Opcodes.ALOAD, 0);
        m.visitInsn(Opcodes.ICONST_0);
        m.visitTypeInsn(Opcodes.ANEWARRAY, "java/net/URL");
        m.visitInsn(Opcodes.ACONST_NULL);
        m.visitMethodInsn(Opcodes.INVOKESPECIAL, parent, "<init>",
            "([Ljava/net/URL;Ljava/security/AccessControlContext;)V", false);
        m.visitVarInsn(Opcodes.ALOAD, 0);
        m.visitVarInsn(Opcodes.ALOAD, 1);
        m.visitFieldInsn(Opcodes.PUTFIELD, SUBCLASS, "original", parentDesc);
        m.visitVarInsn(Opcodes.ALOAD, 0);
        m.visitVarInsn(Opcodes.ALOAD, 2);
        m.visitFieldInsn(Opcodes.PUTFIELD, SUBCLASS, "find", "L" + function + ";");
        m.visitInsn(Opcodes.RETURN);
        m.visitMaxs(0, 0);
        m.visitEnd();

        boolean indexed = false;
        for (Method method : ucp.getDeclaredMethods()) {
            final int modifiers = method.getModifiers();
            if (!java.lang.reflect.Modifier.isPublic(modifiers) || java.lang.reflect.Modifier.isStatic(modifiers)) {
                continue;
            }
            final String desc = Type.getMethodDescriptor(method);
            m = writer.visitMethod(Opcodes.ACC_PUBLIC, method.getName(), desc, null, null);
            m.visitCode();
            m.visitVarInsn(Opcodes.ALOAD, 0);
            if (method.getName().equals("findResource") && desc.equals("(Ljava/lang/String;Z)Ljava/net/URL;")) {
                indexed = true;
                m.visitFieldInsn(Opcodes.GETFIELD, SUBCLASS, "find", "L" + function + ";");
                m.visitVarInsn(Opcodes.ALOAD, 1);
                m.visitMethodInsn(Opcodes.INVOKEINTERFACE, function, "apply", "(Ljava/lang/Object;)Ljava/lang/Object;", true);
                m.visitTypeInsn(Opcodes.CHECKCAST, "java/net/URL");
            } else {
                m.visitFieldInsn(Opcodes.GETFIELD, SUBCLASS, "original", parentDesc);
                int local = 1;
                for (Type argument : Type.getArgumentTypes(method)) {
                    m.visitVarInsn(argument.getOpcode(Opcodes.ILOAD), local);
                    local += argument.getSize();
                }
                m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, parent, method.getName(), desc, false);
            }
            m.visitInsn(Type.getReturnType(method).getOpcode(Opcodes.IRETURN));
            m.visitMaxs(0, 0);
            m.visitEnd();
        }
        if (!indexed) {
            throw new NoSuchMethodException("findResource(String, boolean)");
        }
        writer.visitEnd();
        // MethodHandles.privateLookupIn(ucp, lookup()).defineClass(bytes): Java 9 API, compiled for Java 8.
        final MethodHandles.Lookup inside = (MethodHandles.Lookup) MethodHandles.class
            .getMethod("privateLookupIn", Class.class, MethodHandles.Lookup.class).invoke(null, ucp, MethodHandles.lookup());
        return (Class<?>) MethodHandles.Lookup.class.getMethod("defineClass", byte[].class).invoke(inside, (Object) writer.toByteArray());
    }
}
