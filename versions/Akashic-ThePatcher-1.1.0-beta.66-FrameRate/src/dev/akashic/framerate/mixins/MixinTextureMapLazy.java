package dev.akashic.framerate.mixins;

import java.util.List;

import com.akashic.thepatcher.module.framerate.LazyAnimations;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TextureMap.class, priority = 1500, remap = false)
public abstract class MixinTextureMapLazy {

    @Unique
    private LazyAnimations akashic$lazy;

    /** Only Angelica's version of updateAnimations asks for the size of the list; the vanilla one iterates. */
    @Redirect(method = "func_94248_c()V", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I", remap = false),
        require = 0, expect = 0, remap = false)
    private int akashic$onlySeenSprites(List<?> animated) {
        LazyAnimations lazy = this.akashic$lazy;
        if (lazy == null) this.akashic$lazy = lazy = new LazyAnimations();
        return lazy.update(animated) ? 0 : animated.size();
    }

    @Inject(method = "func_110571_b(Lnet/minecraft/client/resources/IResourceManager;)V", at = @At("RETURN"),
        require = 0, expect = 0, remap = false)
    private void akashic$stitchedAgain(IResourceManager manager, CallbackInfo ci) {
        if (this.akashic$lazy != null) this.akashic$lazy.invalidate();
    }
}
