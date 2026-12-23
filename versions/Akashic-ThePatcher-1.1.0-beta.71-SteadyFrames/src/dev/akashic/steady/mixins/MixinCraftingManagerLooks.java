package dev.akashic.steady.mixins;

import java.util.List;

import com.akashic.thepatcher.module.steady.RecipeLooks;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See RecipeLooks. */
@Mixin(value = CraftingManager.class, remap = false)
public abstract class MixinCraftingManagerLooks {

    @Shadow
    private List<?> field_77597_b;

    @Inject(method = "func_82787_a", at = @At("HEAD"), require = 0)
    private void akashic$beginLook(InventoryCrafting grid, World world, CallbackInfoReturnable<ItemStack> cir,
        @Share("look") LocalRef<RecipeLooks> look) {
        look.set(RecipeLooks.begin(grid, world));
    }

    /** The "0" of the loop over the recipes, the first after the game has tried to repair two worn tools. */
    @ModifyExpressionValue(method = "func_82787_a", require = 0, at = @At(value = "CONSTANT", args = "intValue=0"), slice = @Slice(
        from = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;<init>(Lnet/minecraft/item/Item;II)V"),
        to = @At(value = "INVOKE", target = "Ljava/util/List;size()I")))
    private int akashic$startLook(int zero, @Share("look") LocalRef<RecipeLooks> look) {
        final RecipeLooks own = look.get();
        return own == null ? zero : own.from();
    }

    @WrapOperation(method = "func_82787_a", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/item/crafting/IRecipe;func_77569_a(Lnet/minecraft/inventory/InventoryCrafting;Lnet/minecraft/world/World;)Z"))
    private boolean akashic$askRecipe(IRecipe recipe, InventoryCrafting grid, World world, Operation<Boolean> asks,
        @Share("look") LocalRef<RecipeLooks> look) {
        final RecipeLooks own = look.get();
        if (own == null) return asks.call(recipe, grid, world);
        return own.asks(recipe) && own.said(recipe, asks.call(recipe, grid, world));
    }

    @Inject(method = "func_82787_a", at = @At("RETURN"), require = 0)
    private void akashic$endLook(InventoryCrafting grid, World world, CallbackInfoReturnable<ItemStack> cir,
        @Share("look") LocalRef<RecipeLooks> look) {
        final RecipeLooks own = look.get();
        if (own != null) own.end(this.field_77597_b.size());
    }
}
