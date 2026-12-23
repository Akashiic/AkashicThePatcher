package com.akashic.thepatcher.module.steady;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;

/**
 * IndustrialCraft 2 reads the fields of a machine until the end of the packet, and knows the end by the exception. Java makes
 * the list of all callers for it, once for each machine that comes into view. The same exception without that list.
 */
public final class PacketEnds {

    private static final boolean ENABLED = SteadyFrames.enabled("packetEnds");
    private static final EOFException END = new End();

    private PacketEnds() {}

    // The packet is an array in memory: nothing available is the end.

    public static int readInt(DataInputStream in) throws IOException {
        if (ENABLED && in.available() == 0) throw END;
        return in.readInt();
    }

    public static String readUTF(DataInputStream in) throws IOException {
        if (ENABLED && in.available() == 0) throw END;
        return in.readUTF();
    }

    private static final class End extends EOFException {
        private static final long serialVersionUID = 1L;

        End() {
            super("End of an IndustrialCraft 2 packet, without a stack trace");
        }

        @Override
        public synchronized Throwable fillInStackTrace() {
            return this;
        }
    }
}
