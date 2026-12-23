package mekanism.common.multipart;

import mekanism.api.transmitters.DynamicNetwork;

/** Compile-time shape only; the mod supplies the class. */
public class MultipartTransmitter<A, N extends DynamicNetwork<A, N>> {
    public boolean hasTransmitterNetwork() {
        return false;
    }

    public N getTransmitterNetwork() {
        return null;
    }
}
