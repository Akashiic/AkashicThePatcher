package dev.akashic.voicechat.client.audio.capture;

import java.util.List;

/** Compile stub of AkashicVoiceChat; not in the JAR. The gate gives it the devices. */
public final class JavaSoundCaptureBackend implements AudioCaptureBackend {

    public static final JavaSoundCaptureBackend INSTANCE = new JavaSoundCaptureBackend();
    public static AudioCaptureBackend devices;

    @Override
    public AudioCaptureDevice open(String deviceId) throws AudioCaptureException {
        return devices.open(deviceId);
    }

    @Override
    public List<AudioCaptureDeviceInfo> listDevices() {
        return devices.listDevices();
    }

    @Override
    public String name() {
        return devices.name();
    }
}
