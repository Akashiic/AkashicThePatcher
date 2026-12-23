package dev.akashic.dimensionswitch.mixins;

import com.akashic.thepatcher.module.dimensionswitch.ChunkSweep;

import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ExtendedBlockStorage.class, remap = false)
public abstract class MixinExtendedBlockStorageCount {

    @Shadow
    private int field_76682_b;

    @Shadow
    private int field_76683_c;

    @Inject(method = "func_76672_e", at = @At("HEAD"), cancellable = true)
    private void akashic$countFromIds(CallbackInfo ci) {
        final int count = ChunkSweep.count((ExtendedBlockStorage) (Object) this);
        if (count >= 0) {
            this.field_76682_b = count & 0xFFFF;
            this.field_76683_c = count >>> 16;
            ci.cancel();
        }
    }
}
