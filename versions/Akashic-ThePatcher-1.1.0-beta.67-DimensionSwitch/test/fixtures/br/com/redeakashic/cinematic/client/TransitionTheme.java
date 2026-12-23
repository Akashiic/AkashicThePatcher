package br.com.redeakashic.cinematic.client;

/** The shape of the method that beta.67 edits. */
public final class TransitionTheme {
    private static Object backdrop;
    private static long lastFrame;

    public void tick() {
        if (backdrop != null && System.nanoTime() - lastFrame > 1000000000L) {
            backdrop = null;
        }
    }
}
