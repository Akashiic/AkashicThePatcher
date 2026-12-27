package com.seibel.distanthorizons.forge17;

import com.seibel.distanthorizons.common.commonMixins.MixinChunkMapCommon;
import com.seibel.distanthorizons.common.util.ProxyUtil;
import com.seibel.distanthorizons.common.util.threading.ServerThreadTaskHandler;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper;
import com.seibel.distanthorizons.core.api.internal.ServerApi;
import com.seibel.distanthorizons.core.api.internal.SharedApi;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

public class ForgeServerProxy {
    private final boolean isDedicated;

    public ForgeServerProxy(boolean isDedicated) {
        this.isDedicated = isDedicated;
    }

    public void serverChunkLoadEvent(ChunkEvent.Load event) {
        if (!(event.world instanceof WorldServer)) return;
        Chunk chunk = event.getChunk();
        Object levelWrapper = ProxyUtil.getLevelWrapper(GetEventLevel(event));
        ChunkWrapper chunkWrapper = new ChunkWrapper(chunk, levelWrapper);
        if (!chunk.field_76646_k || !chunk.field_150814_l) return;
        ServerApi.INSTANCE.serverChunkLoadEvent(chunkWrapper, levelWrapper);
    }

    public void serverChunkSaveEvent(ChunkDataEvent.Save event) {
        if (!(event.world instanceof WorldServer)) return;
        MixinChunkMapCommon.onChunkSave((WorldServer) event.world, event.getChunk());
    }

    public void clickBlockEvent(PlayerInteractEvent event) {
        if (!(event.world instanceof WorldServer) || event.world.field_72995_K) return;
        World world = event.world;
        int blockX = event.x;
        int blockZ = event.z;
        Object wrappedLevel = getServerLevelWrapper((WorldServer) world);
        if (DimensionManager.getWorld(world.field_73011_w.field_76574_g) != world
            || SharedApi.isChunkAtBlockPosAlreadyUpdating(wrappedLevel, blockX, blockZ)) return;
        ServerThreadTaskHandler.INSTANCE.queueTask(() -> {
            if (DimensionManager.getWorld(world.field_73011_w.field_76574_g) != world) return null;
            return new ChunkWrapper(null, blockX + blockZ == 0 ? wrappedLevel : null);
        });
    }

    private static World GetEventLevel(WorldEvent event) {
        return event.world;
    }

    private static Object getServerLevelWrapper(WorldServer world) {
        return world;
    }
}
