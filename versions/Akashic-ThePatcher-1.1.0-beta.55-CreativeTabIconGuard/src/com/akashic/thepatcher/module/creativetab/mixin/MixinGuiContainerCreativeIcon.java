package com.akashic.thepatcher.module.creativetab.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GuiContainerCreative.class, remap = false)
public abstract class MixinGuiContainerCreativeIcon {
    @Unique
    private static final Set<CreativeTabs> akashic$reportedTabs =
            Collections.newSetFromMap(new IdentityHashMap<CreativeTabs, Boolean>());

    // Match runtime SRG and development MCP calls. Keep the tab background and render-state cleanup.
    @WrapWithCondition(method = "func_147051_a(Lnet/minecraft/creativetab/CreativeTabs;)V", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/RenderItem;func_82406_b"
                    + "(Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/client/renderer/texture/TextureManager;"
                    + "Lnet/minecraft/item/ItemStack;II)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/RenderItem;func_77021_b"
                    + "(Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/client/renderer/texture/TextureManager;"
                    + "Lnet/minecraft/item/ItemStack;II)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/RenderItem;renderItemAndEffectIntoGUI"
                    + "(Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/client/renderer/texture/TextureManager;"
                    + "Lnet/minecraft/item/ItemStack;II)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/RenderItem;renderItemOverlayIntoGUI"
                    + "(Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/client/renderer/texture/TextureManager;"
                    + "Lnet/minecraft/item/ItemStack;II)V")
    }, require = 0, expect = 2, remap = false)
    private boolean akashic$hasCreativeTabIcon(RenderItem renderer, FontRenderer font, TextureManager textures,
            ItemStack icon, int x, int y, @Local(argsOnly = true) CreativeTabs tab) {
        if (icon != null && icon.func_77973_b() != null) {
            return true;
        }
        if (akashic$reportedTabs.add(tab)) {
            LogManager.getLogger("Akashic-ThePatcher").warn(
                    "Skipping invalid creative tab icon for {} ({})", tab.func_78013_b(), tab.getClass().getName());
        }
        return false;
    }
}
