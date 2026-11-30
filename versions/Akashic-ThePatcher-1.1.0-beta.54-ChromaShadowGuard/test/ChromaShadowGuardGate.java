import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Runs the bundled ChromaShadowGuardTransformer on a real Akashic Chromatic Expansion mixin class (compiled from its
 * 1.33.2 source) with a Wizardry shape on the class path, as Mixin would read it, and checks the result:
 *
 *   java ChromaShadowGuardGate <mixin classes dir> <mixin class> <expect: patched|unpatched> [renamed fields, comma]
 *
 * patched: the listed fields are the mixin's own private, non-final, non-annotated akashicpatcher$<name> fields and
 *   every access in the mixin uses them; every @Shadow left resolves in the target (what Mixin's attachFields checks);
 *   methods, their annotations and the class annotations are unchanged; a second pass changes nothing; the class
 *   passes the JVM verifier (-Xverify:all) when defined.
 * unpatched: same bytes back.
 */
public final class ChromaShadowGuardGate {
    static final String SHADOW = "Lorg/spongepowered/asm/mixin/Shadow;";
    static final String MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;";
    static final String TRANSFORMER = "com.akashic.thepatcher.module.chromashadow.ChromaShadowGuardTransformer";

    public static void main(String[] args) throws Exception {
        final Path dir = Paths.get(args[0]);
        final String name = args[1];
        final String expect = args[2];
        final List<String> renamed = args.length > 3 ? Arrays.asList(args[3].split(",")) : new ArrayList<String>();
        final byte[] original = Files.readAllBytes(dir.resolve(name.replace('.', '/') + ".class"));

        IClassTransformer transformer = null;
        try {
            transformer = (IClassTransformer) Class.forName(TRANSFORMER).newInstance();
        } catch (ClassNotFoundException absent) {
            System.out.println("GATE transformer not in the jar under test");
        }
        final byte[] out = transformer == null ? original : transformer.transform(name, name, original);

        if ("unpatched".equals(expect)) {
            check(Arrays.equals(out, original), "expected the original bytes");
            System.out.println("CHROMA_SHADOW_GUARD_GATE PASS class=" + name + " expect=unpatched");
            return;
        }
        check(!Arrays.equals(out, original), "expected a patched class");
        final ClassNode before = node(original);
        final ClassNode after = node(out);

        for (String f : renamed) {
            check(field(after, f) == null, f + " still declared");
            final FieldNode own = field(after, "akashicpatcher$" + f);
            check(own != null, "akashicpatcher$" + f + " missing");
            check((own.access & Opcodes.ACC_PRIVATE) != 0 && (own.access & Opcodes.ACC_FINAL) == 0, f + " access " + own.access);
            check(empty(own.invisibleAnnotations) && empty(own.visibleAnnotations), f + " still annotated");
            check(own.desc.equals(field(before, f).desc), f + " type changed");
        }
        check(after.fields.size() == before.fields.size(), "field count changed");
        final List<String> targets = targets(after);
        int shadowsLeft = 0;
        for (Object fo : after.fields) {
            final FieldNode f = (FieldNode) fo;
            if (has(f.invisibleAnnotations, SHADOW) || has(f.visibleAnnotations, SHADOW)) {
                shadowsLeft++;
                check(!renamed.contains(f.name), f.name + " still a shadow");
                for (String t : targets) {
                    check(field(node(Files.readAllBytes(Paths.get(ClassLoader.getSystemResource(t + ".class").toURI()))), f.name) != null,
                        "@Shadow " + f.name + " not located in " + t);
                }
            } else if (!f.name.startsWith("akashicpatcher$")) {
                check(field(before, f.name) != null && !has(field(before, f.name).invisibleAnnotations, SHADOW), "unexpected field " + f.name);
            }
        }
        int accesses = 0;
        check(after.methods.size() == before.methods.size(), "method count changed");
        for (int i = 0; i < after.methods.size(); i++) {
            final MethodNode a = (MethodNode) after.methods.get(i), b = (MethodNode) before.methods.get(i);
            check(a.name.equals(b.name) && a.desc.equals(b.desc) && a.access == b.access, "method changed " + b.name);
            check(annotations(a).equals(annotations(b)), "annotations of " + b.name + " changed");
            check(a.instructions.size() == b.instructions.size(), "code size of " + b.name + " changed");
            for (AbstractInsnNode insn = a.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof FieldInsnNode && after.name.equals(((FieldInsnNode) insn).owner)) {
                    final String n = ((FieldInsnNode) insn).name;
                    check(!renamed.contains(n), "access to old field " + n + " in " + a.name);
                    if (n.startsWith("akashicpatcher$")) accesses++;
                }
            }
        }
        check(annotations(after.invisibleAnnotations).equals(annotations(before.invisibleAnnotations)), "class annotations changed");
        check(Arrays.equals(transformer.transform(name, name, out), out), "second pass changed the class");

        final Class<?> defined = new ClassLoader(ChromaShadowGuardGate.class.getClassLoader()) {
            Class<?> define() { return defineClass(name, out, 0, out.length); }
        }.define();
        defined.getDeclaredMethods(); // links: the JVM verifier (-Xverify:all) checks every method
        System.out.println("GATE " + name + ": own fields " + renamed + ", " + accesses + " access(es), " + shadowsLeft
            + " shadow(s) left, all located in " + targets);
        System.out.println("CHROMA_SHADOW_GUARD_GATE PASS class=" + name + " expect=patched");
    }

    static ClassNode node(byte[] b) {
        final ClassNode n = new ClassNode();
        new ClassReader(b).accept(n, 0);
        return n;
    }

    static FieldNode field(ClassNode n, String name) {
        for (Object o : n.fields) if (((FieldNode) o).name.equals(name)) return (FieldNode) o;
        return null;
    }

    static List<String> targets(ClassNode n) {
        final List<String> out = new ArrayList<String>();
        for (Object ao : n.invisibleAnnotations) {
            final AnnotationNode a = (AnnotationNode) ao;
            if (!MIXIN.equals(a.desc)) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2) {
                if ("targets".equals(a.values.get(i))) {
                    for (Object o : (List<?>) a.values.get(i + 1)) out.add(((String) o).replace('.', '/'));
                }
            }
        }
        return out;
    }

    static String annotations(MethodNode m) {
        return annotations(m.invisibleAnnotations) + "|" + annotations(m.visibleAnnotations);
    }

    static String annotations(List<?> list) {
        final StringBuilder b = new StringBuilder();
        if (list != null) for (Object a : list) b.append(str(a)).append(';');
        return b.toString();
    }

    /** Value-based text of an annotation value (nested annotations and arrays included). */
    static String str(Object o) {
        if (o instanceof AnnotationNode) {
            final AnnotationNode a = (AnnotationNode) o;
            return "@" + a.desc + (a.values == null ? "()" : str(a.values));
        }
        if (o instanceof List) {
            final StringBuilder b = new StringBuilder("[");
            for (Object e : (List<?>) o) b.append(str(e)).append(',');
            return b.append(']').toString();
        }
        if (o instanceof String[]) return Arrays.toString((String[]) o);
        return String.valueOf(o);
    }

    static boolean has(List<?> list, String desc) {
        if (list != null) for (Object a : list) if (desc.equals(((AnnotationNode) a).desc)) return true;
        return false;
    }

    static boolean empty(List<?> list) {
        return list == null || list.isEmpty();
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
