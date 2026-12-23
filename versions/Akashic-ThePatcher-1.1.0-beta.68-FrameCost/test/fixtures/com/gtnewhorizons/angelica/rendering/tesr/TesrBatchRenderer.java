package com.gtnewhorizons.angelica.rendering.tesr;

public final class TesrBatchRenderer {
    public static final TesrBatchRenderer INSTANCE = new TesrBatchRenderer();

    public static boolean pass;

    public boolean hasActivePass() {
        return pass;
    }

    public void beginScope() {
        BatchEligibility.log.add("scope");
    }

    public void endScope() {
        BatchEligibility.log.add("/scope");
    }
}
