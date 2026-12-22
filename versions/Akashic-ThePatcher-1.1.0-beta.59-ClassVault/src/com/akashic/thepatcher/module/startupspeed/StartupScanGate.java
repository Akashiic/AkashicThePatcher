package com.akashic.thepatcher.module.startupspeed;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.akashic.thepatcher.core.RuntimeSide;
import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * DragonAPI, RotaryCraft and Inventory Tweaks parse every class the game loads with ASM's tree API, and four of them also
 * write every class back, although each one changes only a few classes. This wraps them in a constant pool check.
 *
 * The four that write every class back also normalise it (max stack and locals are recomputed), and a class edited by an
 * earlier transformer might depend on that. So the last of them in the list still runs on every class that was
 * edited after FML's deobfuscation, which does the same computation for all classes.
 *
 * The mods' jars and classes are not touched (DragonAPI's jar hash check still sees the original file).
 * Also starts StartupSampler, ClassPathIndex and ClassPrefetch, which have their own switches.
 * Client only. Kill-switch: -Dakashic.startupScanGate.disable=true.
 */
public final class StartupScanGate {

    static final String DISABLE = "akashic.startupScanGate.disable";
    static final String DEOBFUSCATION = "cpw.mods.fml.common.asm.transformers.DeobfuscationTransformer";
    static final String INVTWEAKS = "invtweaks.forge.asm.ContainerTransformer";

    private StartupScanGate() {
    }

    @SuppressWarnings("unchecked")
    public static void arm() {
        if (!RuntimeSide.isClient()) {
            return;
        }
        BundleLog.info("Startup recording of the Sampler mod: " + StartupSampler.stop(Launch.classLoader) + ".");
        BundleLog.info("Class path index: " + ClassPathIndex.install(Launch.classLoader) + ".");
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Startup scan gate disabled by -D" + DISABLE + "=true.");
            return;
        }
        try {
            final Field field = LaunchClassLoader.class.getDeclaredField("transformers");
            field.setAccessible(true);
            final List<IClassTransformer> list = (List<IClassTransformer>) field.get(Launch.classLoader);
            BundleLog.info("Class prefetch: " + ClassPrefetch.start(Launch.classLoader, list) + ".");
            BundleLog.info(arm(list));
            ClassPrefetch.vault(Launch.classLoader);
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable error) {
            BundleLog.error("Startup scan gate could not arm; the original transformers stay as they are.", error);
        }
    }

    static String arm(List<IClassTransformer> transformers) {
        int lastRewriter = -1;
        for (int i = 0; i < transformers.size(); i++) {
            if (rewritesEveryClass(mask(transformers.get(i).getClass().getName()))) {
                lastRewriter = i;
            }
        }
        boolean marked = false;
        for (int i = 0; i < lastRewriter; i++) {
            if (DEOBFUSCATION.equals(transformers.get(i).getClass().getName())) {
                transformers.add(i + 1, new GatedTransformer.Mark());
                lastRewriter++;
                marked = true;
                break;
            }
        }
        final StringBuilder gated = new StringBuilder();
        String kept = "none";
        for (int i = 0; i < transformers.size(); i++) {
            final IClassTransformer original = transformers.get(i);
            final Class<?> type = original.getClass();
            final int mask = mask(type.getName());
            if (mask == 0) {
                continue;
            }
            if (i == lastRewriter) {
                kept = type.getName();
                if (marked && type.isMemberClass()) {
                    transformers.set(i, new GatedTransformer.Rewriter(original, mask));
                    kept += " (only if edited)";
                }
                continue;
            }
            Set<String> names = null;
            if (INVTWEAKS.equals(type.getName())) {
                names = invTweaksNames(type);
                if (names == null) {
                    continue;
                }
            }
            transformers.set(i, type.isMemberClass()
                ? new GatedTransformer.Nested(original, mask, names) : new GatedTransformer(original, mask, names));
            gated.append(gated.length() == 0 ? "" : ", ").append(type.getName());
        }
        return "Startup scan gate armed: gated=[" + gated + "], runs on every class=" + kept + ".";
    }

    static int mask(String transformer) {
        switch (transformer) {
            case "Reika.DragonAPI.ASM.DependentMethodStripper": return ClassPoolScan.STRIP;
            case "Reika.DragonAPI.ASM.ClassReparenter": return ClassPoolScan.REPARENT;
            case "Reika.DragonAPI.ASM.SpecialBiomePlacement": return ClassPoolScan.BIOME_LAYER;
            case "Reika.RotaryCraft.Auxiliary.RotaryASMHandler$InterfaceVerifier": return ClassPoolScan.ROTARY;
            case "Reika.DragonAPI.ASM.InterfaceInjector": return ClassPoolScan.INJECT;
            case "Reika.DragonAPI.ASM.StructureLootHooks": return ClassPoolScan.STRUCTURE;
            case INVTWEAKS: return ClassPoolScan.INVTWEAKS;
            default: return 0;
        }
    }

    private static boolean rewritesEveryClass(int mask) {
        return mask == ClassPoolScan.STRIP || mask == ClassPoolScan.REPARENT || mask == ClassPoolScan.BIOME_LAYER
            || mask == ClassPoolScan.ROTARY;
    }

    /**
     * The classes Inventory Tweaks picks by name. Its tables are filled on its first call, which has already happened
     * when this runs; null (leave it alone) if not. net.minecraft classes always reach it.
     */
    private static Set<String> invTweaksNames(Class<?> type) {
        try {
            final Field ready = type.getDeclaredField("containerClassName");
            ready.setAccessible(true);
            if (ready.get(null) == null) {
                return null;
            }
            final Set<String> names = new HashSet<String>();
            for (String table : new String[] {"standardClasses", "configClasses", "compatibilityClasses"}) {
                final Field field = type.getDeclaredField(table);
                field.setAccessible(true);
                for (Object key : ((Map<?, ?>) field.get(null)).keySet()) {
                    names.add((String) key);
                }
            }
            return names;
        } catch (ReflectiveOperationException | RuntimeException changed) {
            return null;
        }
    }
}
