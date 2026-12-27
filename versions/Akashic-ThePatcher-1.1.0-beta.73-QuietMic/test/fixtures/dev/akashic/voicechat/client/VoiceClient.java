package dev.akashic.voicechat.client;

import dev.akashic.voicechat.client.audio.capture.AudioCaptureException;

/** The microphone part of the client as in the versions of the mod before its own fix; the time is the test's. */
public final class VoiceClient {

    private static final long MIC_RETRY_NANOS = 3_000_000_000L;

    public long now = 1;
    public long end;
    public String selected = "";
    public int starts;
    private MicCapture micCapture;
    private long lastMicAttemptNanos;

    /** Plays the loop for some seconds. */
    public void run(long seconds) {
        end = now + seconds * 1_000_000_000L;
        maintenanceLoop();
    }

    public synchronized void restartMicCapture() {
        micCapture = null;
        lastMicAttemptNanos = 0L;
        startMicCapture();
    }

    public String microphone() {
        return micCapture == null ? null : micCapture.device.description();
    }

    public void lose() {
        micCapture = null;
    }

    private void maintenanceLoop() {
        while (now < end) {
            now += 20_000_000L;
            if (micCapture == null && now - lastMicAttemptNanos >= MIC_RETRY_NANOS) startMicCapture();
        }
    }

    private synchronized void startMicCapture() {
        if (micCapture != null) return;
        lastMicAttemptNanos = now;
        starts++;
        try {
            final MicCapture started = new MicCapture(selected);
            started.start();
            micCapture = started;
        } catch (AudioCaptureException | RuntimeException failure) {
            micCapture = null;
        }
    }
}
