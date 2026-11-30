package com.akashic.chromawizardryserverfix;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.launchwrapper.Launch;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

/**
 * Runtime side: drops from Akashic Chromatic Expansion's late mixin list each mixin that has a @Shadow field none of
 * its installed target classes has (Mixin would fail the whole required config on it). A mixin whose class or targets
 * cannot be read is kept as it is (Mixin itself skips missing targets with a warning).
 */
public final class LateMixinFilter {

    static final String PACKAGE = "br/com/redeakashic/chromaabilities/mixin/";
    static final String MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;";
    static final String SHADOW = "Lorg/spongepowered/asm/mixin/Shadow;";

    private LateMixinFilter() {
    }

    public static List<String> filter(List<String> mixins) {
        if (mixins == null) {
            return null;
        }
        try {
            final ClassLoader loader = loader();
            final List<String> kept = new ArrayList<String>(mixins.size());
            int dropped = 0;
            for (String mixin : mixins) {
                final String why = unresolvedShadows(loader, mixin);
                if (why == null) {
                    kept.add(mixin);
                } else {
                    dropped++;
                    Log.warn("late mixin " + mixin + " not registered: " + why
                        + " (it could never apply; the rest of mixins.akashicchroma.late.json is unchanged)");
                }
            }
            Log.info("Akashic Chromatic Expansion late mixins: " + kept.size() + " registered, " + dropped + " left out");
            return dropped == 0 ? mixins : kept;
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable error) {
            Log.error("late mixin filter failed; list left as it is", error);
            return mixins;
        }
    }

    /** null when the mixin can stay, else which shadow fields are missing from which target. */
    static String unresolvedShadows(ClassLoader loader, String mixin) {
        final byte[] own = read(loader, PACKAGE + mixin.replace('.', '/') + ".class");
        if (own == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(own).accept(node, ClassReader.SKIP_CODE);
        final AnnotationNode annotation = find(node.invisibleAnnotations, MIXIN);
        if (annotation == null) {
            return null;
        }
        final List<ClassNode> targets = new ArrayList<ClassNode>();
        final List<String> names = new ArrayList<String>();
        for (String target : targets(annotation)) {
            final byte[] b = read(loader, target + ".class");
            if (b != null) {
                final ClassNode t = new ClassNode();
                new ClassReader(b).accept(t, ClassReader.SKIP_CODE);
                targets.add(t);
                names.add(target.replace('/', '.'));
            }
        }
        if (targets.isEmpty()) {
            return null;
        }
        final List<String> missing = new ArrayList<String>();
        for (Object o : node.fields) {
            final FieldNode f = (FieldNode) o;
            if (find(f.invisibleAnnotations, SHADOW) == null && find(f.visibleAnnotations, SHADOW) == null) {
                continue;
            }
            boolean anywhere = false;
            for (ClassNode t : targets) {
                for (Object to : t.fields) {
                    if (f.name.equals(((FieldNode) to).name)) {
                        anywhere = true;
                    }
                }
            }
            if (!anywhere) {
                missing.add(f.name);
            }
        }
        return missing.isEmpty() ? null : "@Shadow field(s) " + missing + " not in " + names;
    }

    static List<String> targets(AnnotationNode mixin) {
        final List<String> out = new ArrayList<String>();
        if (mixin.values == null) {
            return out;
        }
        for (int i = 0; i + 1 < mixin.values.size(); i += 2) {
            final Object key = mixin.values.get(i);
            final Object value = mixin.values.get(i + 1);
            if (!(value instanceof List)) {
                continue;
            }
            for (Object v : (List<?>) value) {
                if ("value".equals(key) && v instanceof Type) {
                    out.add(((Type) v).getInternalName());
                } else if ("targets".equals(key) && v instanceof String) {
                    out.add(((String) v).replace('.', '/'));
                }
            }
        }
        return out;
    }

    static AnnotationNode find(List<?> list, String desc) {
        if (list != null) {
            for (Object o : list) {
                if (o instanceof AnnotationNode && desc.equals(((AnnotationNode) o).desc)) {
                    return (AnnotationNode) o;
                }
            }
        }
        return null;
    }

    static ClassLoader loader() {
        ClassLoader loader = null;
        try {
            loader = Launch.classLoader;
        } catch (Throwable absent) {
            // no LaunchWrapper (tests)
        }
        return loader != null ? loader : LateMixinFilter.class.getClassLoader();
    }

    static byte[] read(ClassLoader loader, String resource) {
        try (InputStream in = loader.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) {
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }
}
