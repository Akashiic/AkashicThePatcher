package dev.akashic.voicechat.client.audio.capture;

/** Compile stub of AkashicVoiceChat; not in the JAR. */
public final class AudioCaptureDeviceInfo {

    private final String id;
    private final String displayName;

    public AudioCaptureDeviceInfo(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }
}
