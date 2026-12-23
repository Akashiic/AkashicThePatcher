package dev.akashic.steady.mixins;

import java.util.List;

import com.akashic.thepatcher.module.steady.PlayersStay;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The entities of a chunk leave the world with it. See PlayersStay. */
@Mixin(value = World.class, remap = false)
public abstract class MixinWorldKeepsPlayers {

    @Shadow
    public boolean field_72995_K;

    @ModifyVariable(method = "func_72828_b", at = @At("HEAD"), argsOnly = true, require = 0)
    private List<?> akashic$playersStay(List<?> leaving) {
        return field_72995_K ? leaving : PlayersStay.without(leaving);
    }
}
