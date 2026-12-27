package com.seibel.distanthorizons.core.api.internal;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper;

public class ServerApi {
    public static final ServerApi INSTANCE = new ServerApi();
    public int loaded;

    public void serverChunkLoadEvent(ChunkWrapper chunk, Object level) {
        loaded++;
    }
}
