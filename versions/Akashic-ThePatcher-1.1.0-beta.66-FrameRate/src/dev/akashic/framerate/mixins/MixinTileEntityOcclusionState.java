package dev.akashic.framerate.mixins;

import com.akashic.thepatcher.module.framerate.OcclusionState;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = TileEntity.class, remap = false)
public abstract class MixinTileEntityOcclusionState implements OcclusionState.Holder {

    @Unique
    private transient OcclusionState akashic$occlusion;

    @Override
    public OcclusionState akashic$occlusion() {
        return this.akashic$occlusion;
    }

    @Override
    public void akashic$setOcclusion(OcclusionState state) {
        this.akashic$occlusion = state;
    }
}
