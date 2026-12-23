package dev.akashic.dimensionswitch.mixins;

import com.akashic.thepatcher.module.dimensionswitch.DimensionSwitch;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Minecraft.class, remap = false)
public abstract class MixinMinecraftSwitch {

    @Inject(method = "func_71411_J", at = @At("HEAD"))
    private void akashic$countFrame(CallbackInfo ci) {
        DimensionSwitch.frame();
    }

    @Inject(method = "func_71353_a(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V", at = @At("HEAD"))
    private void akashic$worldChanged(WorldClient world, String message, CallbackInfo ci) {
        if (world != null) {
            DimensionSwitch.worldChanged();
        }
    }
}
