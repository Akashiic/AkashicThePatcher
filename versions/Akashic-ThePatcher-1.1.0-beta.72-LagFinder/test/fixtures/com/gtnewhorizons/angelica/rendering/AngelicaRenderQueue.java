package com.gtnewhorizons.angelica.rendering;

public class AngelicaRenderQueue {

    public static long time;

    public static long getLastFrameTimeNs() {
        return time;
    }

    public static long getLastFrameLongestTaskNs() {
        return time / 2;
    }

    public static int getQueueDepth() {
        return 9;
    }
}
