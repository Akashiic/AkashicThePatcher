package dev.akashic.steady.mixins;

import com.akashic.thepatcher.module.steady.SteadyFrames;
import com.akashic.thepatcher.module.steady.TaskPacing;
import com.akashic.thepatcher.module.steady.TickPacing;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Minecraft.class, remap = false)
public abstract class MixinMinecraftPacing {

    @Shadow
    public WorldClient field_71441_e;

    @Shadow
    private boolean field_71445_n;

    @Inject(method = "func_71411_J", at = @At("HEAD"))
    private void akashic$newFrame(CallbackInfo ci) {
        SteadyFrames.frame(this.field_71441_e != null);
    }

    /** The condition of the loop over runTick. */
    @ModifyExpressionValue(method = "func_71411_J", at = @At(value = "FIELD", target = "Lnet/minecraft/util/Timer;field_74280_b:I"))
    private int akashic$paceTicks(int elapsed) {
        return TickPacing.limit(elapsed, this.field_71441_e != null && !this.field_71445_n);
    }

    @ModifyExpressionValue(method = "func_71407_l", at = @At(value = "INVOKE", target = "Ljava/util/Queue;isEmpty()Z"))
    private boolean akashic$paceTasks(boolean empty) {
        return TaskPacing.stop(empty, this.field_71441_e != null);
    }
}
