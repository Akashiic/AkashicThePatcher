package mekanism.common.multipart;

import codechicken.lib.render.CCModel;

import net.minecraftforge.common.util.ForgeDirection;

/** Compile-time shape only; the mod supplies the class. */
public abstract class PartSidedPipe {
    public enum ConnectionType {
        NORMAL, PUSH, PULL, NONE
    }

    public ConnectionType getConnectionType(ForgeDirection side) {
        return null;
    }

    public CCModel getModelForSide(ForgeDirection side, boolean internal) {
        return null;
    }
}
