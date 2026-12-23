package dev.akashic.steady.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.akashic.thepatcher.module.steady.SteadyFrames;

/**
 * The client sets the rule "doDaylightCycle" on every tick, and each time the game tries to read "true" as two kinds of number,
 * with an exception for each. A rule that is set to the text that it has stays as it is.
 */
@Mixin(targets = "net.minecraft.world.GameRules$Value", remap = false)
public abstract class MixinGameRulesValue {

    private static final boolean AKASHIC$ENABLED = SteadyFrames.enabled("sameRules");

    @Shadow
    private String field_82762_a;

    @Inject(method = "func_82757_a", at = @At("HEAD"), cancellable = true, require = 0)
    private void akashic$same(String text, CallbackInfo call) {
        if (AKASHIC$ENABLED && text != null && text.equals(field_82762_a)) call.cancel();
    }
}
