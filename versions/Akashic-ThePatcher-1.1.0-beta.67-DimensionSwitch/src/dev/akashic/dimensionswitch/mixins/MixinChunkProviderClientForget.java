package dev.akashic.dimensionswitch.mixins;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.akashic.thepatcher.module.dimensionswitch.OldWorlds;

import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.util.LongHashMap;

/**
 * Lets go of every chunk without unloading them one by one: nobody listens to a world that is gone. Hodgepodge and
 * CoreTweaks put their own map here, and Hodgepodge takes the list away.
 */
@Mixin(value = ChunkProviderClient.class, remap = false)
public abstract class MixinChunkProviderClientForget implements OldWorlds.ChunkStore {

    @Shadow
    private LongHashMap field_73236_b;

    @Shadow
    private List<?> field_73237_c;

    @Override
    public void akashic$forgetChunks() throws ReflectiveOperationException {
        this.field_73236_b = this.field_73236_b.getClass().getConstructor().newInstance();
        if (this.field_73237_c != null) {
            this.field_73237_c.clear();
        }
    }
}
