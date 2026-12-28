import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.lwjgl.openal.AL10;

import paulscode.sound.SoundBuffer;
import paulscode.sound.SoundSystem;
import paulscode.sound.SoundSystemConfig;
import paulscode.sound.SoundSystemLogger;
import paulscode.sound.codecs.CodecJOrbis;
import paulscode.sound.libraries.LibraryLWJGLOpenAL;

/**
 * Minecraft's own sound engine with a made-up sound card (org/lwjgl here): a looped sound whose file fails, then a second long sound, while
 * a thread asks what the game asks in each tick.
 *
 *   SoundGate <what fails> <frozen | plays | silent> tone.ogg
 *   SoundGate decode tone.ogg          the length and the sum of all that the codec gives
 *
 * first: the second opening, as in the report. later: the third. cut: the file ends in the middle. breaks: it cannot be read to its end once.
 * gone: it is there no more.
 */
public final class SoundGate {

    public static void main(String[] args) throws Exception {
        if (args[0].equals("decode")) {
            decode(new File(args[1]).toURI().toURL());
            return;
        }
        final String kind = args[0];
        final byte[] sound = Files.readAllBytes(new File(args[2]).toPath());
        final AtomicInteger opens = new AtomicInteger();
        final URL url = new URL(null, "test:ambience.ogg", new URLStreamHandler() {
            @Override
            protected URLConnection openConnection(URL url) {
                return new URLConnection(url) {
                    @Override
                    public void connect() {}

                    @Override
                    public InputStream getInputStream() throws IOException {
                        return open(kind, opens.incrementAndGet(), sound);
                    }
                };
            }
        });

        final AtomicInteger lines = new AtomicInteger();
        SoundSystemConfig.addLibrary(LibraryLWJGLOpenAL.class);
        SoundSystemConfig.setCodec("ogg", CodecJOrbis.class);
        SoundSystemConfig.setLogger(new SoundSystemLogger() {
            @Override
            public void message(String message, int indent) {
                lines.incrementAndGet();
            }

            @Override
            public void importantMessage(String message, int indent) {
                lines.incrementAndGet();
            }

            @Override
            public void errorMessage(String type, String message, int indent) {
                lines.incrementAndGet();
            }
        });
        final SoundSystem system = new SoundSystem(LibraryLWJGLOpenAL.class);
        system.newStreamingSource(true, "ambience", url, "ambience.ogg", true, 0, 0, 0, 0, 0);
        system.play("ambience");
        final AtomicLong ticks = new AtomicLong();
        final Thread game = new Thread("Client thread") {
            @Override
            public void run() {
                while (true) {
                    system.playing("ambience");
                    system.setVolume("ambience", 1);
                    ticks.incrementAndGet();
                    try {
                        Thread.sleep(5);
                    } catch (InterruptedException ignored) {}
                }
            }
        };
        game.setDaemon(true);
        game.start();
        Thread.sleep(2500);
        system.newStreamingSource(true, "music", new File(args[2]).toURI().toURL(), "music.ogg", false, 0, 0, 0, 0, 0);
        system.play("music");
        Thread.sleep(1500);
        final long before = ticks.get();
        final long played = AL10.played;
        Thread.sleep(1500);
        final String result = ticks.get() == before ? "frozen" : AL10.played > played ? "plays" : "silent";
        System.out.println("SOUND " + kind + ": " + result + " opens=" + opens + " log lines=" + lines);
        if (!result.equals(args[1])) throw fail("expected " + args[1]);
        if (result.equals("frozen") && !Arrays.toString(game.getStackTrace()).contains("SoundSystem.playing")) throw fail("another freeze");
        // Without a wait between the tries it would be 200 a second.
        if (!result.equals("frozen") && lines.get() > 200) throw fail("log full of lines");
        System.exit(0);
    }

    static void decode(URL url) throws Exception {
        SoundSystemConfig.setLogger(new SoundSystemLogger());
        final CodecJOrbis codec = new CodecJOrbis();
        if (!codec.initialize(url)) throw fail("not opened");
        final MessageDigest sum = MessageDigest.getInstance("SHA-256");
        long length = 0;
        while (!codec.endOfStream()) {
            final SoundBuffer buffer = codec.read();
            if (buffer == null || buffer.audioData == null) continue;
            length += buffer.audioData.length;
            sum.update(buffer.audioData);
        }
        System.out.println("DECODE " + length + " " + new BigInteger(1, sum.digest()).toString(16));
    }

    static InputStream open(String kind, int time, byte[] sound) throws IOException {
        if (kind.equals("first") && time == 2 || kind.equals("later") && time == 3 || kind.equals("gone") && time >= 3) {
            throw new IOException("Resource does not exist");
        }
        if (kind.equals("cut")) return new ByteArrayInputStream(sound, 0, sound.length / 2);
        if (!kind.equals("breaks") || time != 3) return new ByteArrayInputStream(sound);
        return new FilterInputStream(new ByteArrayInputStream(sound)) {
            private int left = sound.length;

            @Override
            public int read(byte[] into, int offset, int length) throws IOException {
                if ((left -= length) < 0) throw new IOException("closed");
                return super.read(into, offset, length);
            }
        };
    }

    static Error fail(String message) {
        System.out.println("FAILED: " + message);
        System.exit(1);
        return new AssertionError(message);
    }
}
