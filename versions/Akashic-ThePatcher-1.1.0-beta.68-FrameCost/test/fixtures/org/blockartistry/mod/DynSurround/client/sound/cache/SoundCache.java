package org.blockartistry.mod.DynSurround.client.sound.cache;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

/** Keeps the bytes of a small sound, or nothing for a sound to be read when it is opened. */
public final class SoundCache {
    public static final List<String> read = new ArrayList<>();
    private static final Map<ResourceLocation, Object> cache = new HashMap<>();
    public static final byte[] SILENCE = getBuffer(new ResourceLocation("dsurround:sounds/ambient/silence.ogg"));

    private static byte[] getBuffer(ResourceLocation resource) {
        read.add(resource.toString());
        return new byte[] { 1 };
    }

    /** What the URL of the sound would hold. */
    public static Object getURLForSoundResource(ResourceLocation resource) {
        Object url = cache.get(resource);
        if (url == null) {
            final byte[] bytes = getBuffer(resource);
            url = bytes == null ? "opened when it plays" : bytes;
            cache.put(resource, url);
        }
        return url;
    }
}
