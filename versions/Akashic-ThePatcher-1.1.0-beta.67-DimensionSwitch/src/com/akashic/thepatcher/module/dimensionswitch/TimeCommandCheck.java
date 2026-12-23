package com.akashic.thepatcher.module.dimensionswitch;

import net.minecraft.command.CommandTime;

/**
 * Galacticraft's worlds ask on every read of the time whether the /time command is the caller, by collecting the classes
 * of the whole call stack; on Java 21 that took about a tenth of the client thread there. MixinCommandTimeFlag now marks
 * when the command is running, so any other moment has its answer without looking.
 */
public final class TimeCommandCheck {

    static final boolean ENABLED = DimensionSwitch.enabled("timeCommandCheck");

    private static volatile boolean marked;
    private static final ThreadLocal<int[]> DEPTH = new ThreadLocal<int[]>() {
        @Override
        protected int[] initialValue() {
            return new int[1];
        }
    };

    private TimeCommandCheck() {}

    /** A command was created with the marks in place. */
    public static void created() {
        marked = true;
    }

    public static void enter() {
        DEPTH.get()[0]++;
    }

    public static void exit() {
        DEPTH.get()[0]--;
    }

    /** From JavaUtil.isCalledBy(Class): true when the command cannot be on the stack. Commands run on the server's thread. */
    public static boolean cannotBeCaller(Class<?> caller) {
        return ENABLED && caller == CommandTime.class
            && (DimensionSwitch.onClientThread() || marked && DEPTH.get()[0] == 0);
    }
}
