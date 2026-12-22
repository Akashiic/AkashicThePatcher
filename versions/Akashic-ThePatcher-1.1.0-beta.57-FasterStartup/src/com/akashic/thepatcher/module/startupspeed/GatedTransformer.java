package com.akashic.thepatcher.module.startupspeed;

import java.util.Set;

import net.minecraft.launchwrapper.IClassTransformer;

/**
 * Stands in LaunchClassLoader's list where a slow transformer was. Calls it only for classes it could change
 * (see StartupScanGate); every other class passes through as the same array.
 *
 * Mixingasm excludes untrusted transformers from Mixin's pre-reads by canonical name, while Mixin compares binary names,
 * so a top-level transformer is excluded and a nested one is not. The wrapper keeps that: a top-level delegate gets this
 * class, a nested one gets GatedTransformer.Nested.
 */
public class GatedTransformer implements IClassTransformer {

    final IClassTransformer delegate;
    private final int mask;
    private final Set<String> names;

    GatedTransformer(IClassTransformer delegate, int mask, Set<String> names) {
        this.delegate = delegate;
        this.mask = mask;
        this.names = names;
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes != null && bytes.length != 0 && (ClassPoolScan.flags(bytes) & mask) == 0
            && (names == null || !needsByName(transformedName))) {
            return bytes;
        }
        return delegate.transform(name, transformedName, bytes);
    }

    private boolean needsByName(String transformedName) {
        return transformedName == null || transformedName.startsWith("net.minecraft.") || names.contains(transformedName);
    }

    static final class Nested extends GatedTransformer {
        Nested(IClassTransformer delegate, int mask, Set<String> names) {
            super(delegate, mask, names);
        }
    }
}
