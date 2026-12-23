package dev.akashic.dimensionswitch.mixins;

import com.akashic.thepatcher.module.dimensionswitch.TimeCommandCheck;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.command.CommandTime;
import net.minecraft.command.ICommandSender;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks when a method of the /time command that touches the world is running. */
@Mixin(value = CommandTime.class, remap = false)
public abstract class MixinCommandTimeFlag {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void akashic$created(CallbackInfo ci) {
        TimeCommandCheck.created();
    }

    @WrapMethod(method = "func_71515_b")
    private void akashic$markCommand(ICommandSender sender, String[] arguments, Operation<Void> original) {
        TimeCommandCheck.enter();
        try {
            original.call(sender, arguments);
        } finally {
            TimeCommandCheck.exit();
        }
    }

    @WrapMethod(method = {"func_71552_a", "func_71553_b"})
    private void akashic$markChange(ICommandSender sender, int time, Operation<Void> original) {
        TimeCommandCheck.enter();
        try {
            original.call(sender, time);
        } finally {
            TimeCommandCheck.exit();
        }
    }
}
