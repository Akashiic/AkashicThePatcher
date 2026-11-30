package com.akashic.thepatcher.module.chromashadow;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

import com.akashic.thepatcher.core.RuntimeSide;
import com.akashic.thepatcher.util.BundleLog;

import makamys.mixingasm.api.MixinSafeTransformer;

/**
 * Akashic Chromatic Expansion mixin shadow guard (beta.54). Client only.
 *
 * Akashic Chromatic Expansion 1.33.2 registers its late mixins (mixins.akashicchroma.late.json, "required": true)
 * against the server's builds of other mods. compat.emp.WizardryForcefieldMixin shadows
 * EntityForcefield.ownerName / ownerCache, fields of the server's Electroblob's Wizardry; the client's
 * Electroblob's Wizardry 1.1.6 has no such fields, so Mixin fails the whole config and the client stops in pre-init:
 *   InvalidMixinException: @Shadow field ownerName was not located in the target class
 *   electroblob.wizardry.entity.construct.EntityForcefield. No refMap loaded.
 *   (NoClassDefFoundError: electroblob/wizardry/entity/construct/EntityForcefield in WizardryRegistry.registerEntities)
 *
 * Edit, per mixin class of Akashic Chromatic Expansion (package br.com.redeakashic.chromaabilities.mixin), as Mixin
 * reads it: a @Shadow field that is in none of the mixin's target classes (read from the installed jars, unchanged)
 * stops being a shadow and becomes the mixin's own private field, renamed akashicpatcher$<name> (with every
 * GETFIELD/PUTFIELD of it in the mixin) so it cannot clash with anything in the target. Such a field always holds its
 * default value (null / 0 / false): the code reading it sees "no owner" and does nothing, which is what the
 * server-side logic means on a client whose Wizardry has no owner fields. Nothing else changes: shadows that resolve,
 * injectors, methods. With the server's Wizardry (fields present) nothing is touched.
 *
 * Fails closed per field: a field is left as it is when no target class can be read, when it is present in some
 * targets but not in others, or when a target has a field of that name with another type; the edited class must pass
 * the ASM BasicVerifier. Mixin reads mixin classes through the transformers it trusts; UniMixins' Mixingasm trusts
 * this one through @MixinSafeTransformer (beta.39's lesson). Kill-switch -Dakashic.chromaShadowGuard.disable=true.
 */
@MixinSafeTransformer
public final class ChromaShadowGuardTransformer implements IClassTransformer {

    static final String PACKAGE = "br.com.redeakashic.chromaabilities.mixin.";
    static final String CONFIG_RES = "mixins.akashicchroma.late.json";
    static final String DISABLE = "akashic.chromaShadowGuard.disable";
    static final String MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;";
    static final String SHADOW = "Lorg/spongepowered/asm/mixin/Shadow;";
    static final String FINAL = "Lorg/spongepowered/asm/mixin/Final;";
    static final String MUTABLE = "Lorg/spongepowered/asm/mixin/Mutable;";
    static final String PREFIX = "akashicpatcher$";

    private static volatile String armed;
    private static volatile boolean offLogged;
    /** Mixin can read a mixin class more than once: each "left alone" warning is logged once per class. */
    private static final java.util.Set<String> warned =
        java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    /** Called by AkashicThePatcherLoadingPlugin.getASMTransformerClass right after beta.53's NeoStatesWaterPassTransformer. */
    public static void register(List<String> transformers) {
        if (RuntimeSide.isClient()) {
            transformers.add(ChromaShadowGuardTransformer.class.getName());
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        final String target = transformedName == null ? name : transformedName;
        if (target == null || !target.startsWith(PACKAGE)) {
            return bytes;
        }
        if (Boolean.getBoolean(DISABLE)) {
            if (!offLogged) {
                offLogged = true;
                BundleLog.info("Chroma mixin shadow guard disabled by -D" + DISABLE + "=true.");
            }
            return bytes;
        }
        if (!"armed".equals(armState())) {
            return bytes;
        }
        try {
            final ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            final String result = patch(node, ChromaShadowGuardTransformer.class.getClassLoader());
            if (result == null) {
                return bytes;
            }
            if (!result.startsWith("ok")) {
                if (warned.add(target)) BundleLog.warn("Chroma mixin shadow guard skipped for " + target + ": " + result
                    + "; original bytecode retained.");
                return bytes;
            }
            final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            BundleLog.info("Chroma mixin shadow guard applied: " + target + " (" + result.substring(3) + ").");
            warned.add(target); // a "left alone" part is already in this line
            return writer.toByteArray();
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable error) {
            BundleLog.error("Chroma mixin shadow guard rejected " + target + "; original bytecode retained.", error);
            return bytes;
        }
    }

    /** "armed", or why not (decided once, logged once). */
    static String armState() {
        String state = armed;
        if (state == null) {
            synchronized (ChromaShadowGuardTransformer.class) {
                state = armed;
                if (state == null) {
                    state = ChromaShadowGuardTransformer.class.getClassLoader().getResource(CONFIG_RES) == null
                        ? "no Akashic Chromatic Expansion (" + CONFIG_RES + ")" : "armed";
                    armed = state;
                    if ("armed".equals(state)) {
                        BundleLog.info("Chroma mixin shadow guard armed (Akashic Chromatic Expansion present).");
                    } else {
                        BundleLog.info("Chroma mixin shadow guard not needed: " + state + ".");
                    }
                }
            }
        }
        return state;
    }

    /** null when nothing to do, "ok <detail>" when patched, else why not. */
    static String patch(ClassNode node, ClassLoader loader) throws Exception {
        final AnnotationNode mixin = find(node.invisibleAnnotations, MIXIN);
        final AnnotationNode mixinVisible = mixin != null ? mixin : find(node.visibleAnnotations, MIXIN);
        if (mixinVisible == null) {
            return null;
        }
        final List<String> targets = targets(mixinVisible);
        final List<ClassNode> read = new ArrayList<ClassNode>();
        for (String t : targets) {
            final byte[] b = read(loader, t + ".class");
            if (b != null) {
                final ClassNode c = new ClassNode();
                new ClassReader(b).accept(c, ClassReader.SKIP_CODE);
                read.add(c);
            }
        }
        final Map<String, String> renamed = new HashMap<String, String>();
        final List<String> problems = new ArrayList<String>();
        final List<String> missingIn = new ArrayList<String>();
        for (Object fo : node.fields) {
            final FieldNode f = (FieldNode) fo;
            if (!removeAnnotation(f, SHADOW, false)) {
                continue;
            }
            if (f.name.startsWith(PREFIX)) {
                continue;
            }
            if (read.isEmpty()) {
                return null; // no target readable: Mixin skips such targets itself, leave the class alone
            }
            int present = 0;
            boolean otherType = false;
            for (ClassNode c : read) {
                for (Object tfo : c.fields) {
                    final FieldNode tf = (FieldNode) tfo;
                    if (tf.name.equals(f.name)) {
                        if (tf.desc.equals(f.desc)) {
                            present++;
                        } else {
                            otherType = true;
                        }
                    }
                }
            }
            if (present == read.size()) {
                continue;
            }
            if (present > 0) {
                problems.add(f.name + " is in some targets but not in others");
                continue;
            }
            if (otherType) {
                problems.add(f.name + " has another type in the target");
                continue;
            }
            if ((f.access & Opcodes.ACC_STATIC) != 0) {
                problems.add(f.name + " is static");
                continue;
            }
            renamed.put(f.name + " " + f.desc, PREFIX + f.name);
            missingIn.add(f.name);
        }
        if (renamed.isEmpty()) {
            return problems.isEmpty() ? null : join(problems);
        }
        for (Object fo : node.fields) {
            final FieldNode f = (FieldNode) fo;
            final String to = renamed.get(f.name + " " + f.desc);
            if (to == null) {
                continue;
            }
            removeAnnotation(f, SHADOW, true);
            removeAnnotation(f, FINAL, true);
            removeAnnotation(f, MUTABLE, true);
            f.access = (f.access & ~(Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED | Opcodes.ACC_FINAL)) | Opcodes.ACC_PRIVATE;
            f.name = to;
        }
        int sites = 0;
        for (Object mo : node.methods) {
            final MethodNode m = (MethodNode) mo;
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof FieldInsnNode) {
                    final FieldInsnNode fi = (FieldInsnNode) insn;
                    final String to = renamed.get(fi.name + " " + fi.desc);
                    if (to != null && node.name.equals(fi.owner)) {
                        fi.name = to;
                        sites++;
                    }
                }
            }
            if (m.instructions.size() > 0) {
                new Analyzer(new BasicVerifier()).analyze(node.name, m);
            }
        }
        final StringBuilder detail = new StringBuilder("ok ");
        detail.append(join(missingIn)).append(" not in ").append(join(targets).replace('/', '.'))
            .append("; now own empty field(s), ").append(sites).append(" access(es)");
        if (!problems.isEmpty()) {
            detail.append("; left alone: ").append(join(problems));
        }
        return detail.toString();
    }

    /** Internal names of the @Mixin targets (value = classes, targets = names). */
    static List<String> targets(AnnotationNode mixin) {
        final List<String> out = new ArrayList<String>();
        final Object value = value(mixin, "value");
        if (value instanceof List) {
            for (Object o : (List<?>) value) {
                if (o instanceof Type) {
                    out.add(((Type) o).getInternalName());
                }
            }
        }
        final Object names = value(mixin, "targets");
        if (names instanceof List) {
            for (Object o : (List<?>) names) {
                if (o instanceof String) {
                    out.add(((String) o).replace('.', '/'));
                }
            }
        }
        return out;
    }

    /** Whether the field carries the annotation; removes it when asked. */
    static boolean removeAnnotation(FieldNode f, String desc, boolean remove) {
        return scan(f.invisibleAnnotations, desc, remove) | scan(f.visibleAnnotations, desc, remove);
    }

    static boolean scan(List<?> list, String desc, boolean remove) {
        if (list == null) {
            return false;
        }
        boolean found = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (desc.equals(((AnnotationNode) list.get(i)).desc)) {
                found = true;
                if (remove) {
                    list.remove(i);
                }
            }
        }
        return found;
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

    static Object value(AnnotationNode a, String key) {
        if (a.values == null) {
            return null;
        }
        for (int i = 0; i + 1 < a.values.size(); i += 2) {
            if (key.equals(a.values.get(i))) {
                return a.values.get(i + 1);
            }
        }
        return null;
    }

    static String join(List<String> parts) {
        final StringBuilder b = new StringBuilder();
        for (String p : parts) {
            if (b.length() > 0) {
                b.append(", ");
            }
            b.append(p);
        }
        return b.toString();
    }

    static byte[] read(ClassLoader loader, String resource) {
        try (InputStream in = loader.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            final byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) {
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        } catch (java.io.IOException e) {
            return null;
        }
    }
}
