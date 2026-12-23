package com.falsepattern.endlessids.mixin.helpers;

import net.minecraft.world.chunk.NibbleArray;

/** Compile-only: the part of EndlessIDs' interface that ChunkSweep reads. */
public interface SubChunkBlockHook {

    byte[] eid$getB1();

    NibbleArray eid$getB2Low();

    NibbleArray eid$getB2High();

    byte[] eid$getB3();
}
