package dev.akashic.dimensionswitch.mixins;

import java.util.Arrays;

import com.akashic.thepatcher.module.dimensionswitch.ChunkSweep;

import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Also the anchor of ChunkSweepPlugin, which edits Chunk after this Mixin is applied. */
@Mixin(value = Chunk.class, remap = false)
public abstract class MixinChunkHeightMap {

    @Shadow
    private ExtendedBlockStorage[] field_76652_q;

    @Shadow
    public int[] field_76638_b;

    @Shadow
    public int[] field_76634_f;

    @Shadow
    public int field_82912_p;

    @Shadow
    public boolean field_76643_l;

    @Inject(method = "func_76590_a", at = @At("HEAD"), cancellable = true)
    private void akashic$heightsFromIds(CallbackInfo ci) {
        final int lowest = ChunkSweep.heights((Chunk) (Object) this, this.field_76652_q, this.field_76634_f);
        if (lowest >= 0) {
            Arrays.fill(this.field_76638_b, -999);
            this.field_82912_p = lowest;
            this.field_76643_l = true;
            ci.cancel();
        }
    }
}
