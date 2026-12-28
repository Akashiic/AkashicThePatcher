package com.akashic.forbiddenbackhand.util;

/**
 * The log of the Backhand module. Some servers send their channels again every 5 seconds, and the same line came each time with another
 * number: it is written when something else than the number changed.
 */
public final class PatchLog {

    public static final String PREFIX = "[Akashic-ThePatcher/Backhand] ";

    private static final String REPEATED = "remote channel register";
    private static final String NUMBER = ", generation=";
    private static String last;

    private PatchLog() {}

    public static void info(String message) {
        if (message != null && message.startsWith(REPEATED) && isRepeated(message)) return;
        System.out.println(PREFIX + message);
    }

    private static synchronized boolean isRepeated(String message) {
        final int number = message.lastIndexOf(NUMBER);
        final String news = number < 0 ? message : message.substring(0, number);
        if (news.equals(last)) return true;
        last = news;
        return false;
    }

    public static void warn(String message) {
        System.err.println(PREFIX + "WARN: " + message);
    }

    public static void error(String message, Throwable error) {
        System.err.println(PREFIX + "ERROR: " + message);
        if (error != null) error.printStackTrace(System.err);
    }
}
