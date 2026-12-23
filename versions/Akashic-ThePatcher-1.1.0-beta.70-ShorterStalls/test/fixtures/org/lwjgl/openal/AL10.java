package org.lwjgl.openal;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the OpenAL library of the game calls; it remembers the sizes of the sounds that arrive, in order, and what plays. */
public final class AL10 {
    public static final List<Integer> UPLOADED = Collections.synchronizedList(new ArrayList<Integer>());
    private static final Set<Integer> PLAYING = Collections.synchronizedSet(new HashSet<Integer>());
    private static final int STATE = 4112, PLAYS = 4114;
    private static int next = 1;

    private static void name(IntBuffer into) {
        for (int i = into.position(); i < into.limit(); i++) into.put(i, next++);
    }

    public static void alGenBuffers(IntBuffer into) {
        name(into);
    }

    public static void alGenSources(IntBuffer into) {
        name(into);
    }

    public static void alBufferData(int buffer, int format, ByteBuffer data, int rate) {
        UPLOADED.add(data.remaining());
    }

    public static int alGetError() {
        return 0;
    }

    public static int alGetBufferi(int buffer, int name) {
        return 1;
    }

    public static int alGetSourcei(int source, int name) {
        return name == STATE && PLAYING.contains(source) ? PLAYS : 0;
    }

    public static boolean alIsBuffer(int buffer) {
        return true;
    }

    public static void alDeleteBuffers(IntBuffer buffers) {}

    public static void alDeleteSources(IntBuffer sources) {}

    public static void alDopplerFactor(float value) {}

    public static void alDopplerVelocity(float value) {}

    public static void alListener(int name, FloatBuffer values) {}

    public static void alListenerf(int name, float value) {}

    public static void alSource(int source, int name, FloatBuffer values) {}

    public static void alSourcef(int source, int name, float value) {}

    public static void alSourcei(int source, int name, int value) {}

    public static void alSourcePause(int source) {}

    public static void alSourcePlay(int source) {
        PLAYING.add(source);
    }

    public static void alSourceQueueBuffers(int source, IntBuffer buffers) {}

    public static void alSourceRewind(int source) {}

    public static void alSourceStop(int source) {
        PLAYING.remove(source);
    }

    public static void alSourceStop(IntBuffer sources) {}

    public static void alSourceUnqueueBuffers(int source, IntBuffer buffers) {}
}
