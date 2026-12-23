package ic2.core.network;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** How IndustrialCraft 2 reads the machines of a packet, down to what is done with them. */
public class NetworkManagerClient {

    public static final List<String> SEEN = new ArrayList<>();
    public static final List<Throwable> ENDS = new ArrayList<>();

    public static void read(byte[] data) throws IOException {
        processInitPacket(data);
    }

    private static void processInitPacket(byte[] data) throws IOException {
        final DataInputStream is = new DataInputStream(new ByteArrayInputStream(data));
        final int dimension = is.readInt();
        while (true) {
            final int x;
            try {
                x = is.readInt();
            } catch (EOFException end) {
                ENDS.add(end);
                is.close();
                return;
            }
            final int y = is.readInt();
            final int z = is.readInt();
            final byte[] fields = new byte[is.readInt()];
            is.readFully(fields);
            final DataInputStream stream = new DataInputStream(new ByteArrayInputStream(fields));
            String all = dimension + ":" + x + "," + y + "," + z;
            while (true) {
                final String name;
                try {
                    name = stream.readUTF();
                } catch (EOFException end) {
                    ENDS.add(end);
                    break;
                }
                all += " " + name + "=" + stream.readByte();
            }
            SEEN.add(all);
        }
    }
}
