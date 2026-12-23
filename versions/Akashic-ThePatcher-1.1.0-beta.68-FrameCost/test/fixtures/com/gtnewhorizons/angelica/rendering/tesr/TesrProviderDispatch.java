package com.gtnewhorizons.angelica.rendering.tesr;

import net.minecraft.tileentity.TileEntity;

public final class TesrProviderDispatch {
    public static boolean provided;

    public static boolean tryRender(Object renderer, TileEntity tile, double x, double y, double z) {
        BatchEligibility.log.add("provider");
        return provided;
    }
}
