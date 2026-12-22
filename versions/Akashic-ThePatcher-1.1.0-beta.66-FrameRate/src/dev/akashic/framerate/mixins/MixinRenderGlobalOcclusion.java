package dev.akashic.framerate.mixins;

import com.akashic.thepatcher.module.framerate.OcclusionCulling;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderGlobal.class, priority = 1500, remap = false)
public abstract class MixinRenderGlobalOcclusion {

    private static final String RENDER_ENTITIES =
        "func_147589_a(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/client/renderer/culling/ICamera;F)V";

    @Inject(method = RENDER_ENTITIES, at = @At("HEAD"), require = 0, remap = false)
    private void akashic$beginOcclusion(EntityLivingBase viewer, ICamera camera, float partialTicks, CallbackInfo ci) {
        OcclusionCulling.begin(viewer, partialTicks);
    }

    @Inject(method = RENDER_ENTITIES, at = @At("RETURN"), require = 0, remap = false)
    private void akashic$endOcclusion(EntityLivingBase viewer, ICamera camera, float partialTicks, CallbackInfo ci) {
        OcclusionCulling.end();
    }
}
