package paulscode.sound;

public interface ICodec {
    void reverseByteOrder(boolean reverse);

    boolean initialize(java.net.URL url);

    boolean initialized();

    SoundBuffer read();

    SoundBuffer readAll();

    boolean endOfStream();

    void cleanup();

    javax.sound.sampled.AudioFormat getAudioFormat();
}
