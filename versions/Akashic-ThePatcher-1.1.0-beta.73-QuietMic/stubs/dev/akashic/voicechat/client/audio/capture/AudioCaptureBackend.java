package dev.akashic.voicechat.client.audio.capture;

import java.util.List;

/** Compile stub of AkashicVoiceChat; not in the JAR. */
public interface AudioCaptureBackend {

    AudioCaptureDevice open(String deviceId) throws AudioCaptureException;

    List<AudioCaptureDeviceInfo> listDevices();

    String name();
}
