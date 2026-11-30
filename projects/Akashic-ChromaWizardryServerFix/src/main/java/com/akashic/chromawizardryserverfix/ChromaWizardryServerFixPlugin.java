package com.akashic.chromawizardryserverfix;

import java.util.Map;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/**
 * Dedicated server only. Akashic Chromatic Expansion 1.33.2 registers late mixins written against another build of
 * Electroblob's Wizardry: compat.emp.WizardryForcefieldMixin shadows EntityForcefield.ownerName / ownerCache, which
 * Electroblob's Wizardry 1.1.6 does not have. Its mixin config is "required", so the server stops in pre-init:
 *   InvalidMixinException: @Shadow field ownerName was not located in the target class
 *   electroblob.wizardry.entity.construct.EntityForcefield
 *   (NoClassDefFoundError: electroblob/wizardry/entity/construct/EntityForcefield in WizardryRegistry.registerEntities)
 *
 * This coremod leaves every class of the addon as it is except the list its late mixin loader returns
 * (AkashicLateMixins.getMixins): a mixin with a @Shadow field that none of its installed target classes has is taken
 * out of that list, with a log line. Such a mixin can never apply; every other mixin is registered as before.
 * Kill-switch -Dakashic.chromaWizardryServerFix.disable=true. On a client this coremod does nothing.
 */
@IFMLLoadingPlugin.Name("AkashicChromaWizardryServerFix")
@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.SortingIndex(1003)
public final class ChromaWizardryServerFixPlugin implements IFMLLoadingPlugin {

    static final String DISABLE = "akashic.chromaWizardryServerFix.disable";

    @Override
    public String[] getASMTransformerClass() {
        if (Boolean.getBoolean(DISABLE)) {
            Log.info("disabled by -D" + DISABLE + "=true");
            return new String[0];
        }
        if (!FMLLaunchHandler.side().isServer()) {
            Log.info("not a dedicated server: nothing to do");
            return new String[0];
        }
        return new String[] { LateMixinListTransformer.class.getName() };
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
