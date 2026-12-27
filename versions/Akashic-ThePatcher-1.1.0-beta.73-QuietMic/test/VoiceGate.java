import java.io.File;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

import com.akashic.thepatcher.module.voice.Microphones;
import com.akashic.thepatcher.module.voice.VoiceTransformer;

import dev.akashic.voicechat.client.VoiceClient;
import dev.akashic.voicechat.client.audio.capture.AudioCaptureBackend;
import dev.akashic.voicechat.client.audio.capture.AudioCaptureDevice;
import dev.akashic.voicechat.client.audio.capture.AudioCaptureDeviceInfo;
import dev.akashic.voicechat.client.audio.capture.AudioCaptureException;
import dev.akashic.voicechat.client.audio.capture.JavaSoundCaptureBackend;
import dev.akashic.voicechat.client.audio.capture.OpenALCaptureBackend;

import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

/** The changes of module/voice, applied by the real transformer to fixtures with the calls of the mod. */
public final class VoiceGate {

    private static final String[] TARGETS = {"dev.akashic.voicechat.client.VoiceClient",
        "dev.akashic.voicechat.client.audio.capture.AutoCaptureBackend"};
    private static final String GONE = "javasound:Microphone of another computer";

    public static void main(String[] args) throws Exception {
        final List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        try {
            for (boolean changed : new boolean[] {false, true}) {
                Launch.classLoader = new LaunchClassLoader(path.toArray(new URL[0]));
                Launch.blackboard = new HashMap<>();
                if (changed) Launch.classLoader.registerTransformer(VoiceTransformer.class.getName());
                Thread.currentThread().setContextClassLoader(Launch.classLoader);
                final Class<?> gate = Class.forName(VoiceGate.class.getName(), true, Launch.classLoader);
                for (String test : changed ? new String[] {"shapes", "retries", "order", "playback", "choice"} : new String[] {"original"}) {
                    gate.getMethod(test).invoke(null);
                    System.out.println(test + " PASS");
                }
            }
            System.out.println("BETA73_VOICE PASS java " + System.getProperty("java.version"));
        } catch (InvocationTargetException e) {
            e.getCause().printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    /** One side of the computer's sound: opens the devices of "working", "" is the first of "present". */
    private static final class Side implements AudioCaptureBackend {
        final String name;
        final long slow;
        final List<String> asked = new ArrayList<>();
        int closed;
        List<String> present = new ArrayList<>();
        List<String> working = new ArrayList<>();

        Side(String name, long slow) {
            this.name = name;
            this.slow = slow;
        }

        @Override
        public AudioCaptureDevice open(final String id) throws AudioCaptureException {
            asked.add(id);
            if (!working.contains(id)) {
                try {
                    Thread.sleep(slow);
                } catch (InterruptedException e) {
                    throw new AssertionError(e);
                }
                throw new AudioCaptureException(name + " cannot open " + id);
            }
            return new AudioCaptureDevice() {
                @Override
                public int read(byte[] buffer, int offset, int length) {
                    return length;
                }

                @Override
                public String backendName() {
                    return name;
                }

                @Override
                public String description() {
                    return name + "|" + id;
                }

                @Override
                public void close() {
                    closed++;
                }
            };
        }

        @Override
        public List<AudioCaptureDeviceInfo> listDevices() {
            final List<AudioCaptureDeviceInfo> all = new ArrayList<>();
            for (String id : present) all.add(new AudioCaptureDeviceInfo(id, id.substring(id.indexOf(':') + 1)));
            return all;
        }

        @Override
        public String name() {
            return name;
        }
    }

    private static Side javaSound;
    private static Side openAl;

    private static VoiceClient client(String selected) {
        JavaSoundCaptureBackend.devices = javaSound = new Side("JavaSound", 0);
        OpenALCaptureBackend.devices = openAl = new Side("OpenAL Capture", 20);
        final VoiceClient client = new VoiceClient();
        client.selected = selected;
        return client;
    }

    /** What the mod did: OpenAL every 3 seconds, and never another microphone. */
    public static void original() {
        final VoiceClient client = client(GONE);
        javaSound.present = javaSound.working = Arrays.asList("javasound:Microphone");
        client.run(300);
        check(client.microphone() == null, "the fixture must have the defect");
        check(openAl.asked.size() >= 99, "OpenAL tries of the original: " + openAl.asked.size());
    }

    private static byte[] bytes(String type) throws Exception {
        try (InputStream in = Launch.classLoader.getResourceAsStream(type.replace('.', '/') + ".class")) {
            final java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            for (int one; (one = in.read()) >= 0;) all.write(one);
            return all.toByteArray();
        }
    }

    public static void shapes() throws Exception {
        final VoiceTransformer transformer = new VoiceTransformer();
        for (String type : TARGETS) {
            final byte[] original = bytes(type);
            final byte[] changed = transformer.transform(type, type, original);
            check(changed != original, type + " not changed");
            check(transformer.transform(type, type, changed) == changed, type + " changed twice");
            check(transformer.transform("x.Other", "x.Other", original) == original, "a foreign class changed");
            // A version with a search of its own.
            for (String own : new String[] {"superviseMicrophone", "forgetFailures"}) {
                final ClassWriter newer = new ClassWriter(0);
                new ClassReader(original).accept(newer, 0);
                newer.visitMethod(Opcodes.ACC_ABSTRACT, own, "()V", null, null).visitEnd();
                final byte[] theirs = newer.toByteArray();
                check(transformer.transform(type, type, theirs) == theirs, type + " of a newer version changed");
            }
        }
        final List<String> list = new ArrayList<>();
        System.setProperty(VoiceTransformer.DISABLE, "true");
        VoiceTransformer.register(list);
        check(list.isEmpty(), "the switch does not work");
        System.clearProperty(VoiceTransformer.DISABLE);
        VoiceTransformer.register(list);
        check(list.size() == 1, "not registered");
    }

    /** A computer without a microphone: an hour of game costs a try per minute, and OpenAL one in this moment of real time. */
    public static void retries() {
        Microphones.again();
        final VoiceClient client = client(GONE);
        client.run(3600);
        check(client.starts >= 60 && client.starts <= 66, "tries in an hour: " + client.starts);
        check(openAl.asked.size() == 1, "OpenAL tries: " + openAl.asked.size());
        // A microphone plugged in is found in a minute, and once lost it is looked for after 3 seconds again.
        javaSound.present = javaSound.working = Arrays.asList("javasound:Microphone");
        client.run(61);
        check("JavaSound|javasound:Microphone".equals(client.microphone()), "not found: " + client.microphone());
        check(Microphones.pause() == 3000000000L, "the wait did not start over");
        // An answer that made nobody wait does not count.
        Microphones.again();
        final VoiceClient early = client(GONE);
        OpenALCaptureBackend.devices = openAl = new Side("OpenAL Capture", 0);
        early.run(30);
        check(openAl.asked.size() == early.starts && early.starts > 2, "free answers were counted");
    }

    private static void takes(VoiceClient client, String microphone) {
        client.run(4);
        check(microphone == null ? client.microphone() == null : microphone.equals(client.microphone()),
            "took " + client.microphone() + " and not " + microphone);
    }

    /** The choice, the system's microphone on both sides, then the others with the likely ones first. */
    public static void order() {
        Microphones.again();
        VoiceClient client = client(GONE);
        javaSound.present = Arrays.asList("javasound:Mixagem estéreo (Realtek)", "javasound:Stereo Mix", "javasound:CABLE Output (VB-Audio)",
            "javasound:立体声混音 (Realtek)", "javasound:線 (USB)", "javasound:Line", "javasound:Webcam");
        javaSound.working = new ArrayList<>(javaSound.present);
        javaSound.working.remove("javasound:Webcam");
        takes(client, "JavaSound|javasound:Line");
        check(javaSound.asked.equals(Arrays.asList(GONE, "", "javasound:Webcam", "javasound:Line")), "asked " + javaSound.asked);
        check(openAl.asked.equals(Arrays.asList("")), "OpenAL asked " + openAl.asked);

        client = client("javasound:Webcam");
        javaSound.present = Arrays.asList("javasound:Line", "javasound:Webcam");
        javaSound.working = Arrays.asList("", "javasound:Line", "javasound:Webcam");
        takes(client, "JavaSound|javasound:Webcam");
        check(javaSound.asked.size() == 1, "the choice was not first: " + javaSound.asked);

        client = client(GONE);
        javaSound.present = Arrays.asList("javasound:Webcam");
        javaSound.working = Arrays.asList("", "javasound:Webcam");
        takes(client, "JavaSound|");
        check(openAl.asked.isEmpty(), "OpenAL asked for nothing");

        client = client("");
        javaSound.present = javaSound.working = Arrays.asList("javasound:Webcam");
        openAl.working = Arrays.asList("");
        takes(client, "OpenAL Capture|");

        client = client("openal:");
        openAl.working = Arrays.asList("openal:");
        javaSound.working = Arrays.asList("");
        takes(client, "OpenAL Capture|openal:");
    }

    /** What the computer plays is not sent to the others unasked, not even when the system calls it its microphone. */
    public static void playback() {
        for (String name : new String[] {"Stereo Mix (Realtek)", "Стерео микшер (Realtek)", "CABLE Output (VB-Audio Virtual Cable)",
            "Monitor of Built-in Audio"}) {
            Microphones.again();
            VoiceClient client = client(GONE);
            javaSound.present = Arrays.asList("javasound:Primary Sound Capture Driver", "javasound:" + name);
            javaSound.working = Arrays.asList("", "javasound:Primary Sound Capture Driver", "javasound:" + name);
            openAl.working = Arrays.asList("");
            takes(client, null);
            client = client("javasound:" + name);
            javaSound.working = Arrays.asList("javasound:" + name);
            takes(client, "JavaSound|javasound:" + name);
        }
        for (String id : new String[] {"", "openal:"}) {
            Microphones.again();
            final VoiceClient client = client(id);
            OpenALCaptureBackend.devices = openAl = new Side("Stereo Mix (OpenAL)", 0);
            openAl.working = Arrays.asList(id);
            takes(client, null);
            check(openAl.closed > 0, "the refused device stays open");
        }
        // Names without a card, as on macOS.
        Microphones.again();
        final VoiceClient client = client("");
        javaSound.present = Arrays.asList("javasound:Default Audio Device", "javasound:BlackHole 2ch", "javasound:Scarlett 2i2 USB");
        javaSound.working = Arrays.asList("");
        takes(client, "JavaSound|");
    }

    /** A choice in the menu is tried at once, on both sides. */
    public static void choice() {
        Microphones.again();
        final VoiceClient client = client(GONE);
        client.run(600);
        final int before = openAl.asked.size();
        openAl.working = Arrays.asList("");
        client.restartMicCapture();
        check(openAl.asked.size() == before + 1 && client.microphone() != null, "the player's choice had to wait");
    }
}
