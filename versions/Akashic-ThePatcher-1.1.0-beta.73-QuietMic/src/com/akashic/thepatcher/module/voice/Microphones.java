package com.akashic.thepatcher.module.voice;

import java.util.List;
import java.util.regex.Pattern;

import com.akashic.thepatcher.util.BundleLog;

import dev.akashic.voicechat.client.audio.capture.AudioCaptureBackend;
import dev.akashic.voicechat.client.audio.capture.AudioCaptureDevice;
import dev.akashic.voicechat.client.audio.capture.AudioCaptureDeviceInfo;
import dev.akashic.voicechat.client.audio.capture.AudioCaptureException;
import dev.akashic.voicechat.client.audio.capture.JavaSoundCaptureBackend;
import dev.akashic.voicechat.client.audio.capture.OpenALCaptureBackend;

/**
 * The search for a microphone, for the versions of AkashicVoiceChat that do not have their own yet. With the chosen microphone gone
 * (another computer's name in the configuration is enough) the mod asked OpenAL for one every 3 seconds, for ever, and never tried the
 * other microphones of the computer. OpenAL answers while it holds the lock of the game's sound, which the game itself waits for
 * in its next sound: a stutter every 3 seconds.
 *
 * Now the system's own microphone comes next, by JavaSound and then by OpenAL, and then the others. A failed try is repeated later
 * and later, up to once a minute, and a failed try of OpenAL that made the game wait not before 2, 5 and then 10 minutes. The
 * player's choice in the menu starts over at once. What records the computer's own sound is never taken unasked.
 */
public final class Microphones {

    private static final long SECOND = 1000000000L;
    private static final long[] PAUSE = {3 * SECOND, 6 * SECOND, 15 * SECOND, 30 * SECOND, 60 * SECOND};
    private static final long[] OPENAL_PAUSE = {120 * SECOND, 300 * SECOND, 600 * SECOND};
    /** An answer that came sooner made nobody wait, such as "no sound engine yet". */
    private static final long FREE = 5000000L;
    /** Stereo Mix in the languages of Windows. */
    private static final Pattern PLAYBACK = pattern(
        "stereo[ -]?mix|miks stereo|stereo kar|mixagem est|mistura est|mezcla est|mixage st|missaggio st"
            + "|\u0441\u0442\u0435\u0440\u0435\u043e ?\u043c\u0438\u043a\u0448|\u30b9\u30c6\u30ec\u30aa ?\u30df\u30ad\u30b5"
            + "|\u7acb\u4f53\u58f0\u6df7\u97f3|\u7acb\u9ad4\u8072\u6df7\u97f3|\uc2a4\ud14c\ub808\uc624 ?\ubbf9\uc2a4"
            + "|what u hear|wave out mix|rec\\.? playback|loopback|\\bmonitor (of|source)");
    /** Cables that carry what the computer plays into them. */
    private static final Pattern CABLE = pattern(
        "vb-audio|cable output|voicemeeter|virtual (audio )?cable|soundflower|blackhole|steam streaming");
    /** No letter of ours before the name of the card: it may be one of the above in a language that is not listed. */
    private static final Pattern UNREADABLE = pattern("^[^a-z(]*(\\(|$)");
    /** The system's microphone once more: "Default Audio Device", or a first entry without a card, as Windows has. */
    private static final Pattern DEFAULT = pattern("default");
    private static final Pattern NO_CARD = pattern("^[^(\\[]*$");
    private static final Pattern MICROPHONE = pattern("\\bmic\\b|mi[ck]r.{1,2}(ph|f)|headset|headphone|\\bfones?\\b|webcam");

    private static int tries;
    private static int openAlFailures;
    private static long openAlFailed;

    private Microphones() {}

    private static Pattern pattern(String names) {
        return Pattern.compile(names, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    /** In place of the 3 seconds between two tries of the voice client. */
    public static synchronized long pause() {
        return PAUSE[Math.max(0, Math.min(tries, PAUSE.length) - 1)];
    }

    /** Before the voice client starts a microphone. */
    public static synchronized void trying() {
        tries++;
    }

    /** After it started. */
    public static synchronized void started() {
        tries = 0;
        openAlFailures = 0;
    }

    /** The player chose a microphone. */
    public static synchronized void again() {
        tries = 0;
        openAlFailures = 0;
    }

    /** In place of the automatic search of the mod. */
    public static AudioCaptureDevice search(String chosen) throws AudioCaptureException {
        final AudioCaptureException failure = new AudioCaptureException("No audio capture backend could open a microphone");
        final String id = chosen == null ? "" : chosen;
        final boolean openAl = id.startsWith("openal:");
        AudioCaptureDevice device = null;
        if (openAl) device = openAl(id, failure);
        else if (!id.isEmpty()) device = javaSound(id, failure);
        if (device != null) return device;

        final List<AudioCaptureDeviceInfo> present = JavaSoundCaptureBackend.INSTANCE.listDevices();
        // The system makes one of them its microphone when there is no other.
        if (onlyPlayback(present)) throw failure;
        device = javaSound("", failure);
        if (device == null && !openAl) device = openAl("", failure);
        for (int round = 0; round < 2; round++) {
            for (AudioCaptureDeviceInfo info : present) {
                final String name = info.displayName();
                if (device != null) break;
                if (MICROPHONE.matcher(name).find() != (round == 0) || playback(name) || UNREADABLE.matcher(name).find()) continue;
                if (!info.id().equals(id)) device = javaSound(info.id(), failure);
            }
        }
        if (device == null) throw failure;
        if (!id.isEmpty()) BundleLog.info("Voice: the chosen microphone did not open; using " + device.description() + ".");
        return device;
    }

    private static boolean playback(String name) {
        return PLAYBACK.matcher(name).find() || CABLE.matcher(name).find();
    }

    private static boolean onlyPlayback(List<AudioCaptureDeviceInfo> present) {
        boolean found = false;
        boolean first = true;
        for (AudioCaptureDeviceInfo info : present) {
            final String name = info.displayName();
            final boolean alias = DEFAULT.matcher(name).find() || first && NO_CARD.matcher(name).find();
            if (playback(name)) found = true;
            else if (MICROPHONE.matcher(name).find() || !alias) return false;
            first = false;
        }
        return found;
    }

    private static AudioCaptureDevice javaSound(String id, AudioCaptureException failure) {
        try {
            return JavaSoundCaptureBackend.INSTANCE.open(id);
        } catch (AudioCaptureException next) {
            failure.addSuppressed(next);
            return null;
        }
    }

    private static AudioCaptureDevice openAl(String id, AudioCaptureException failure) {
        synchronized (Microphones.class) {
            if (openAlFailures > 0
                && System.nanoTime() - openAlFailed < OPENAL_PAUSE[Math.min(openAlFailures, OPENAL_PAUSE.length) - 1]) {
                failure.addSuppressed(new AudioCaptureException("OpenAL found no microphone a moment ago; it is asked again later"));
                return null;
            }
        }
        final AudioCaptureBackend backend = OpenALCaptureBackend.INSTANCE;
        final long start = System.nanoTime();
        AudioCaptureException next;
        try {
            final AudioCaptureDevice device = backend.open(id);
            // "openal:" alone means the system's microphone too, whatever that is by now.
            if (id.length() > "openal:".length() || !PLAYBACK.matcher(device.description()).find()) return device;
            device.close();
            next = new AudioCaptureException("the system's microphone records the computer itself: " + device.description());
        } catch (AudioCaptureException failed) {
            next = failed;
        }
        failure.addSuppressed(next);
        final long end = System.nanoTime();
        if (end - start >= FREE) {
            synchronized (Microphones.class) {
                openAlFailures++;
                openAlFailed = end;
            }
        }
        return null;
    }
}
