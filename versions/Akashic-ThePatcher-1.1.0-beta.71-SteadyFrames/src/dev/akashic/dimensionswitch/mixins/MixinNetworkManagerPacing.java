package dev.akashic.dimensionswitch.mixins;

import java.util.Queue;

import com.akashic.thepatcher.module.dimensionswitch.ChunkPacing;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.network.NetworkManager;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Makes the queue look empty when this frame has applied enough packets. */
@Mixin(value = NetworkManager.class, remap = false)
public abstract class MixinNetworkManagerPacing {

    @Shadow
    @Final
    private boolean field_150747_h;

    @Shadow
    @Final
    private Queue<?> field_150748_i;

    @ModifyExpressionValue(method = "func_74428_b", at = @At(value = "INVOKE", target = "Ljava/util/Queue;isEmpty()Z"))
    private boolean akashic$paceChunks(boolean empty) {
        if (!this.field_150747_h) {
            return empty;
        }
        if (empty) {
            ChunkPacing.finished();
            return true;
        }
        return ChunkPacing.shouldWait(this.field_150748_i);
    }
}
