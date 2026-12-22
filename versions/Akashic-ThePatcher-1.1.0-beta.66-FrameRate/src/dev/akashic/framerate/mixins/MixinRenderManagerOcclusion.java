package dev.akashic.framerate.mixins;

import com.akashic.thepatcher.module.framerate.OcclusionCulling;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RenderManager.class, priority = 1500, remap = false)
public abstract class MixinRenderManagerOcclusion {

    /** renderEntitySimple: the call RenderGlobal makes for each entity in view. */
    @Inject(method = "func_147937_a(Lnet/minecraft/entity/Entity;F)Z", at = @At("HEAD"), cancellable = true, require = 0,
        remap = false)
    private void akashic$skipCovered(Entity entity, float partialTicks, CallbackInfoReturnable<Boolean> cir) {
        if (OcclusionCulling.isCovered(entity)) cir.setReturnValue(Boolean.TRUE);
    }
}
