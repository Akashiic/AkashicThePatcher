import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import net.minecraft.launchwrapper.IClassTransformer;

/**
 * Loads the real AkashicLateMixins (1.33.2 source) through the coremod's transformer, as LaunchClassLoader would,
 * calls getMixins({"wizardry"}) and compares with the untransformed list.
 *
 *   java ServerFixGate <addon classes dir> <expect: dropped|unchanged>
 * Run with -Dstub.side=SERVER|CLIENT; the plugin decides whether the transformer is registered.
 */
public final class ServerFixGate {
    static final String LOADER = "br.com.redeakashic.chromaabilities.mixin.AkashicLateMixins";
    static final String FORCEFIELD = "compat.emp.WizardryForcefieldMixin";

    public static void main(String[] args) throws Exception {
        final byte[] original = Files.readAllBytes(Paths.get(args[0], LOADER.replace('.', '/') + ".class"));
        final Object plugin = Class.forName("com.akashic.chromawizardryserverfix.ChromaWizardryServerFixPlugin").newInstance();
        final String[] transformers = (String[]) plugin.getClass().getMethod("getASMTransformerClass").invoke(plugin);
        byte[] bytes = original;
        for (String t : transformers) {
            bytes = ((IClassTransformer) Class.forName(t).newInstance()).transform(LOADER, LOADER, bytes);
        }
        final List<String> before = call(original), after = call(bytes);
        System.out.println("GATE transformers=" + Arrays.toString(transformers) + " before=" + before.size() + " after=" + after.size());
        if ("dropped".equals(args[1])) {
            check(before.contains(FORCEFIELD) && !after.contains(FORCEFIELD), "forcefield mixin not dropped");
            final List<String> expected = new java.util.ArrayList<String>(before);
            expected.remove(FORCEFIELD);
            check(after.equals(expected), "other entries changed: " + after);
            check(transformers.length == 1, "expected one transformer");
            check(Arrays.equals(bytes, ((IClassTransformer) Class.forName(transformers[0]).newInstance()).transform(LOADER, LOADER, bytes)),
                "second pass changed the class");
        } else {
            check(after.equals(before), "list changed: " + after);
        }
        System.out.println("SERVER_FIX_GATE PASS expect=" + args[1]);
    }

    static List<String> call(final byte[] bytes) throws Exception {
        final ClassLoader loader = new ClassLoader(ServerFixGate.class.getClassLoader()) {
            @Override
            protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!LOADER.equals(name)) return super.loadClass(name, resolve);
                Class<?> c = findLoadedClass(name);
                if (c == null) c = defineClass(name, bytes, 0, bytes.length);
                return c;
            }
        };
        final Class<?> type = loader.loadClass(LOADER);
        final Method m = type.getMethod("getMixins", java.util.Set.class);
        @SuppressWarnings("unchecked")
        final List<String> list = (List<String>) m.invoke(type.newInstance(), new HashSet<String>(Arrays.asList("wizardry")));
        return list;
    }

    static void check(boolean c, String message) {
        if (!c) throw new AssertionError(message);
    }
}
