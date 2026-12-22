package com.akashic.thepatcher.module.framerate;

/** Last occlusion answer for one entity or block entity. */
public final class OcclusionState {

    boolean hidden;
    /** Consecutive checks that found it covered; it only disappears after {@link OcclusionCulling#CHECKS_TO_HIDE}. */
    int covered;
    /** The sample point that was in sight last time, tried first. */
    int seenPoint;
    /** How far it is in the order of the four half-cell shifts of the grid, and the shift of the point that was seen. */
    int turn;
    int seenPhase;
    /** Frame of the last answer, so that a second render pass of the same frame agrees with the first. */
    int frame = -1;
    long checkedAt;
    double cameraX;
    double cameraY;
    double cameraZ;
    double x;
    double y;
    double z;

    /** Holder added to Entity and TileEntity. */
    public interface Holder {

        OcclusionState akashic$occlusion();

        void akashic$setOcclusion(OcclusionState state);
    }
}
