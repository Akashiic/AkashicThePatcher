package dev.akashic.voicechat.client.audio.capture;

import java.util.List;

/** The search as in the versions of the mod before its own fix. */
public final class AutoCaptureBackend implements AudioCaptureBackend {

    public static final AutoCaptureBackend INSTANCE = new AutoCaptureBackend();

    @Override
    public AudioCaptureDevice open(String deviceId) throws AudioCaptureException {
        final boolean openAlFirst = deviceId != null && deviceId.startsWith("openal:");
        final AudioCaptureBackend primary = openAlFirst ? OpenALCaptureBackend.INSTANCE : JavaSoundCaptureBackend.INSTANCE;
        final AudioCaptureBackend fallback = openAlFirst ? JavaSoundCaptureBackend.INSTANCE : OpenALCaptureBackend.INSTANCE;
        AudioCaptureException firstFailure;
        try {
            return primary.open(deviceId != null ? deviceId : "");
        } catch (AudioCaptureException failure) {
            firstFailure = failure;
        }
        try {
            return fallback.open("");
        } catch (AudioCaptureException failure) {
            final AudioCaptureException combined = new AudioCaptureException("No audio capture backend could open a microphone");
            combined.addSuppressed(firstFailure);
            combined.addSuppressed(failure);
            throw combined;
        }
    }

    @Override
    public List<AudioCaptureDeviceInfo> listDevices() {
        return JavaSoundCaptureBackend.INSTANCE.listDevices();
    }

    @Override
    public String name() {
        return "Auto";
    }
}
