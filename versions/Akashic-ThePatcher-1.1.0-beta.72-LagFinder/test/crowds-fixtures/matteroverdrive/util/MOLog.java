package matteroverdrive.util;

public class MOLog {
    public static int errors;

    public static void log(Object level, Throwable error, String text, Object... values) {
        errors++;
    }
}
