package dev.akashic.framerate.mixins;

import com.akashic.thepatcher.module.framerate.OcclusionCulling;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityRendererDispatcher.class, priority = 1500, remap = false)
public abstract class MixinTileEntityDispatcherOcclusion {

    /** renderTileEntity: the call the world renderer makes for each block entity in view. */
    @Inject(method = "func_147544_a(Lnet/minecraft/tileentity/TileEntity;F)V", at = @At("HEAD"), cancellable = true,
        require = 0, remap = false)
    private void akashic$skipCovered(TileEntity tile, float partialTicks, CallbackInfo ci) {
        if (OcclusionCulling.isCovered(tile)) ci.cancel();
    }
}
