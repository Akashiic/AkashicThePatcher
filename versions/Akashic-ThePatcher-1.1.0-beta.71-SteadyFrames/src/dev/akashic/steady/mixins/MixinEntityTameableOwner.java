package dev.akashic.steady.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.akashic.thepatcher.module.steady.SteadyFrames;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;

/**
 * An animal that nobody tamed has an empty owner. Its tasks ask for the owner many times a second, and each time the game reads
 * the empty text as an id, with an exception, to answer null.
 */
@Mixin(value = EntityTameable.class, remap = false)
public abstract class MixinEntityTameableOwner {

    private static final boolean AKASHIC$ENABLED = SteadyFrames.enabled("noOwner");

    @Shadow
    public abstract String func_152113_b();

    @Inject(method = "func_70902_q", at = @At("HEAD"), cancellable = true, require = 0)
    private void akashic$nobody(CallbackInfoReturnable<EntityLivingBase> call) {
        if (AKASHIC$ENABLED && "".equals(func_152113_b())) call.setReturnValue(null);
    }
}
