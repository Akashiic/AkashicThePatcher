package com.akashic.thepatcher.module.framecost;

import com.akashic.thepatcher.util.BundleLog;

import codechicken.lib.vec.Vector3;
import mekanism.client.render.RenderPartTransmitter;
import mekanism.common.multipart.PartMechanicalPipe;
import mekanism.common.multipart.PartPressurizedTube;
import mekanism.common.multipart.PartThermodynamicConductor;
import mekanism.common.multipart.PartUniversalCable;

/**
 * The calls that FrameCostTransformer puts in RenderPartTransmitter.renderContents of Mekanism; false when the original has
 * to run. PipeMeshes does the work with the meshes of Angelica. This class names no type of Angelica: Java checks a whole
 * class before its first line runs, so a class that needs one stops the game where Angelica is not installed, and no
 * "catch" inside it helps.
 */
public final class PipeContents {

    public static final String DISABLE = "akashic.pipeContents.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final boolean SUPPORTED = supported();

    private PipeContents() {}

    private static boolean supported() {
        try {
            PipeMeshes.load();
            return true;
        } catch (LinkageError e) {
            BundleLog.info("Contents of pipes drawn as before: no Angelica meshes (" + e + ").");
            return false;
        }
    }

    public static boolean cable(RenderPartTransmitter renderer, PartUniversalCable cable, Vector3 at) {
        return enabled && SUPPORTED && PipeMeshes.cable(renderer, cable, at);
    }

    public static boolean conductor(RenderPartTransmitter renderer, PartThermodynamicConductor conductor, Vector3 at) {
        return enabled && SUPPORTED && PipeMeshes.conductor(renderer, conductor, at);
    }

    public static boolean tube(RenderPartTransmitter renderer, PartPressurizedTube tube, Vector3 at) {
        return enabled && SUPPORTED && PipeMeshes.tube(renderer, tube, at);
    }

    public static boolean pipe(RenderPartTransmitter renderer, PartMechanicalPipe pipe, Vector3 at) {
        return enabled && SUPPORTED && PipeMeshes.pipe(renderer, pipe, at);
    }
}
