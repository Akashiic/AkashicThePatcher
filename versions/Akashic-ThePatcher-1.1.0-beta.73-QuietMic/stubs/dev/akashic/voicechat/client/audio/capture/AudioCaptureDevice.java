package dev.akashic.voicechat.client.audio.capture;

/** Compile stub of AkashicVoiceChat; not in the JAR. */
public interface AudioCaptureDevice {

    int read(byte[] buffer, int offset, int length);

    String backendName();

    String description();

    void close();
}
