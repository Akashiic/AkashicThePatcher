package dev.akashic.framerate.mixins;

import java.util.List;

import com.akashic.thepatcher.module.framerate.LazyAnimations;
import com.akashic.thepatcher.module.framerate.LazySprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TextureAtlasSprite.class, priority = 1500, remap = false)
public abstract class MixinTextureAtlasSpriteLazy implements LazySprite {

    @Shadow
    protected int field_110983_h; // tickCounter
    @Shadow
    protected int field_110973_g; // frameCounter
    @Shadow
    private AnimationMetadataSection field_110982_k; // animationMetadata
    @Shadow
    protected List<?> field_110976_a; // framesTextureData

    @Unique
    private LazyAnimations akashic$owner;
    @Unique
    private int akashic$tick;
    @Unique
    private boolean akashic$queued;

    // Added by Angelica's own mixin (priority 1000), so it is only there when Angelica is.
    @Inject(method = "angelica$markNeedsAnimationUpdate()V", at = @At("HEAD"), require = 0, expect = 0, remap = false)
    private void akashic$queueWhenSeen(CallbackInfo ci) {
        final LazyAnimations owner = this.akashic$owner;
        if (owner != null && !this.akashic$queued) owner.mark(this);
    }

    @Override
    public LazyAnimations akashic$owner() {
        return this.akashic$owner;
    }

    @Override
    public void akashic$adopt(LazyAnimations owner, int tick) {
        this.akashic$owner = owner;
        this.akashic$tick = tick;
        this.akashic$queued = false;
    }

    @Override
    public boolean akashic$isQueued() {
        return this.akashic$queued;
    }

    @Override
    public void akashic$setQueued(boolean queued) {
        this.akashic$queued = queued;
    }

    @Override
    public void akashic$catchUp(int tick) {
        int missed = tick - this.akashic$tick - 1;
        this.akashic$tick = tick;
        final AnimationMetadataSection animation = this.field_110982_k;
        final List<?> frames = this.field_110976_a;
        if (missed <= 0 || animation == null || frames == null) return;
        final int count = animation.func_110473_c() == 0 ? frames.size() : animation.func_110473_c();
        if (count <= 0) return;
        if (missed > count) {
            int cycle = 0;
            for (int i = 0; i < count; i++) cycle += Math.max(1, animation.func_110472_a(i));
            missed %= cycle;
        }
        int frame = this.field_110973_g;
        int ticks = this.field_110983_h;
        while (missed > 0) {
            final int left = Math.max(1, animation.func_110472_a(frame) - ticks);
            if (missed < left) {
                ticks += missed;
                break;
            }
            missed -= left;
            frame = (frame + 1) % count;
            ticks = 0;
        }
        this.field_110973_g = frame;
        this.field_110983_h = ticks;
    }
}
