package mekanism.common.multipart;

import mekanism.api.transmitters.DynamicNetwork;

/** Compile-time shape only; the mod supplies the class. */
public abstract class PartTransmitter<A, N extends DynamicNetwork<A, N>> extends PartSidedPipe {
    public MultipartTransmitter<A, N> getTransmitter() {
        return null;
    }
}
