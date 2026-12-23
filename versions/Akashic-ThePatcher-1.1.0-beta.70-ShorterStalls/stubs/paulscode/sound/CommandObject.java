package paulscode.sound;

public class CommandObject {
    public static final int INITIALIZE = 1;
    public static final int LOAD_SOUND = 2;
    public static final int UNLOAD_SOUND = 4;
    public static final int NEW_SOURCE = 10;
    public static final int QUICK_PLAY = 12;
    public static final int PLAY = 24;
    public static final int FEED_RAW_AUDIO_DATA = 25;
    public static final int STOP = 27;
    public static final int REMOVE_SOURCE = 33;
    public static final int NEW_LIBRARY = 40;

    public int Command;
    public String[] stringArgs;
    public boolean[] boolArgs;
    public Object[] objectArgs;
}
