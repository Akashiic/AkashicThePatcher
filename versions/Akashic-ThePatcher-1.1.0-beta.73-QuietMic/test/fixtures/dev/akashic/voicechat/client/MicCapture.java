package dev.akashic.voicechat.client;

import dev.akashic.voicechat.client.audio.capture.AudioCaptureDevice;
import dev.akashic.voicechat.client.audio.capture.AudioCaptureException;
import dev.akashic.voicechat.client.audio.capture.AutoCaptureBackend;

public final class MicCapture {

    private final String deviceId;
    AudioCaptureDevice device;

    public MicCapture(String deviceId) {
        this.deviceId = deviceId;
    }

    public synchronized void start() throws AudioCaptureException {
        device = AutoCaptureBackend.INSTANCE.open(deviceId);
    }
}
