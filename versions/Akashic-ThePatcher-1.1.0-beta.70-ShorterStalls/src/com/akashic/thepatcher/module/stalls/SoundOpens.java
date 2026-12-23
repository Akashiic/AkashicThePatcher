package com.akashic.thepatcher.module.stalls;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.akashic.thepatcher.util.BundleLog;

import javax.sound.sampled.AudioFormat;
import paulscode.sound.CommandObject;
import paulscode.sound.CommandThread;
import paulscode.sound.FilenameURL;
import paulscode.sound.ICodec;
import paulscode.sound.Library;
import paulscode.sound.SoundBuffer;
import paulscode.sound.SoundSystem;
import paulscode.sound.SoundSystemConfig;

/**
 * The first time a sound plays, its file is read and decoded. The sound library does it in its own thread, but holds its
 * lock meanwhile, and the game's thread needs that lock on every tick. Dynamic Surroundings goes further and runs the
 * queue of the library on the game's thread after each sound, so the game itself did the decoding.
 *
 * Now the thread of the library decodes a new sound without the lock. Meanwhile the commands of that sound wait in the queue,
 * in their order, and those of the other sounds go on. Because of its queue run, Dynamic Surroundings also took away the
 * second that the game gives a sound to start: on the next tick, one that is not playing is thrown away. So a sound that waits
 * to be played counts as playing.
 */
public final class SoundOpens {

    public static final String DISABLE = "akashic.soundOpens.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final String LIBRARY = "paulscode.sound.libraries.LibraryLWJGLOpenAL";
    /** By name, null for what cannot be read. Of the sound system in use; all of this is guarded by THREAD_SYNC. */
    private static final Map<String, SoundBuffer> decoded = new HashMap<>();
    private static WeakReference<SoundSystem> owner = new WeakReference<>(null);
    /** The thread that is running commands which were chosen here. */
    private static volatile Thread running;

    private static Field queue, library, buffers;
    /** Sounds decoded outside the lock, for tests and measurements. */
    public static volatile int opened;

    private SoundOpens() {}

    /** First thing in SoundSystem.CommandQueue. @return whether the queue was run here */
    public static boolean run(SoundSystem system, CommandObject added) {
        if (added != null || !enabled || running == Thread.currentThread()) return false;
        try {
            final boolean own = Thread.currentThread() instanceof CommandThread;
            while (true) {
                final FilenameURL sound;
                synchronized (SoundSystemConfig.THREAD_SYNC) {
                    if (!usable(system)) return false;
                    sound = runReady(system);
                }
                if (sound == null) return true;
                if (!own) {
                    system.interruptCommandThread();
                    return true;
                }
                final SoundBuffer buffer = open(sound);
                synchronized (SoundSystemConfig.THREAD_SYNC) {
                    decoded.put(sound.getFilename(), buffer);
                }
            }
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            fail(e);
            return false;
        }
    }

    /** First thing in playing(name). @return whether that sound is in the queue to be played */
    public static boolean waits(SoundSystem system, String name) {
        if (!enabled || name == null) return false;
        boolean waits = false;
        try {
            synchronized (SoundSystemConfig.THREAD_SYNC) {
                if (!usable(system)) return false;
                for (Object one : (List<?>) queue.get(system)) {
                    final CommandObject command = (CommandObject) one;
                    if (command == null || !name.equals(name(command))) continue;
                    switch (command.Command) {
                        case CommandObject.NEW_SOURCE:
                        case CommandObject.QUICK_PLAY:
                        case CommandObject.PLAY:
                            waits = true;
                            break;
                        case CommandObject.STOP:
                        case CommandObject.REMOVE_SOURCE:
                            waits = false;
                            break;
                        default:
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            fail(e);
            return false;
        }
        return waits;
    }

    private static void fail(Throwable error) {
        enabled = false;
        BundleLog.error("New sounds are decoded under the lock of the sound library again.", error);
    }

    private static boolean usable(SoundSystem system) throws ReflectiveOperationException {
        if (queue == null) {
            library = field(SoundSystem.class, "soundLibrary");
            buffers = field(Library.class, "bufferMap");
            queue = field(SoundSystem.class, "commandQueue");
        }
        if (owner.get() != system) {
            decoded.clear();
            owner = new WeakReference<>(system);
        }
        final Object target = library.get(system);
        if (target == null || queue.get(system) == null) return false;
        // Hodgepodge puts a class of its own on top of the library of the game, and that one loads the sounds.
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) if (LIBRARY.equals(type.getName())) return true;
        return false;
    }

    /** Runs what does not wait for a sound that has to be decoded. @return the first of those sounds */
    @SuppressWarnings("unchecked")
    private static FilenameURL runReady(SoundSystem system) throws ReflectiveOperationException {
        final List<Object> commands = (List<Object>) queue.get(system);
        if (commands.isEmpty()) return null;
        final Map<?, ?> known = (Map<?, ?>) buffers.get(library.get(system));
        final List<Object> ready = new ArrayList<>(commands.size()), later = new ArrayList<>();
        final Set<String> waiting = new HashSet<>();
        FilenameURL first = null;
        boolean all = false;
        for (Object one : commands) {
            final CommandObject command = (CommandObject) one;
            if (command == null) continue;
            final FilenameURL sound = sound(command);
            final boolean unknown = sound != null && (known == null || known.get(sound.getFilename()) == null)
                && !decoded.containsKey(sound.getFilename());
            if (unknown && first == null) first = sound;
            // These are about every sound.
            if (!later.isEmpty() && (command.Command == CommandObject.INITIALIZE || command.Command == CommandObject.UNLOAD_SOUND
                || command.Command == CommandObject.NEW_LIBRARY)) all = true;
            final String name = name(command);
            if (all || unknown || waiting.contains(name)) {
                later.add(command);
                if (name != null) waiting.add(name);
            } else {
                ready.add(command);
            }
        }
        commands.clear();
        int next = 0;
        running = Thread.currentThread();
        try {
            // The library plays at the end of a run, so what comes after a play, a stop for example, is for another run.
            while (next < ready.size()) {
                final CommandObject command = (CommandObject) ready.get(next++);
                commands.add(command);
                if (next == ready.size() || command.Command == CommandObject.PLAY || command.Command == CommandObject.FEED_RAW_AUDIO_DATA) {
                    system.CommandQueue(null);
                }
            }
        } finally {
            running = null;
            final List<Object> left = (List<Object>) queue.get(system);
            if (left != null) {
                left.addAll(0, later);
                left.addAll(0, ready.subList(next, ready.size()));
            }
        }
        if (first == null) decoded.clear();
        return first;
    }

    private static String name(CommandObject command) {
        return command.stringArgs == null || command.stringArgs.length == 0 ? null : command.stringArgs[0];
    }

    /** What a command loads whole. A sound that is streamed is decoded bit by bit by another thread. */
    private static FilenameURL sound(CommandObject command) {
        final boolean loads = command.Command == CommandObject.LOAD_SOUND
            || (command.Command == CommandObject.NEW_SOURCE || command.Command == CommandObject.QUICK_PLAY) && !command.boolArgs[1];
        return loads && command.objectArgs[0] instanceof FilenameURL ? (FilenameURL) command.objectArgs[0] : null;
    }

    /** As LibraryLWJGLOpenAL.loadSound does. @return null if it cannot be read, which the library then reports */
    private static SoundBuffer open(FilenameURL sound) {
        try {
            final ICodec codec = SoundSystemConfig.getCodec(sound.getFilename());
            final URL url = codec == null ? null : sound.getURL();
            if (url == null) return null;
            codec.reverseByteOrder(true);
            codec.initialize(url);
            final SoundBuffer buffer = codec.readAll();
            codec.cleanup();
            opened++;
            return buffer;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** In LibraryLWJGLOpenAL.loadSound, with the codec it is about to use, under the lock. */
    public static ICodec codec(ICodec codec, FilenameURL sound) {
        final String name = sound.getFilename();
        return codec == null || !decoded.containsKey(name) ? codec : new Decoded(decoded.remove(name));
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        final Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static final class Decoded implements ICodec {
        private SoundBuffer buffer;

        Decoded(SoundBuffer buffer) {
            this.buffer = buffer;
        }

        @Override
        public void reverseByteOrder(boolean reverse) {}

        @Override
        public boolean initialize(URL url) {
            return true;
        }

        @Override
        public boolean initialized() {
            return true;
        }

        @Override
        public SoundBuffer read() {
            return readAll();
        }

        @Override
        public SoundBuffer readAll() {
            final SoundBuffer all = buffer;
            buffer = null;
            return all;
        }

        @Override
        public boolean endOfStream() {
            return buffer == null;
        }

        @Override
        public void cleanup() {
            buffer = null;
        }

        @Override
        public AudioFormat getAudioFormat() {
            return buffer == null ? null : buffer.audioFormat;
        }
    }
}
