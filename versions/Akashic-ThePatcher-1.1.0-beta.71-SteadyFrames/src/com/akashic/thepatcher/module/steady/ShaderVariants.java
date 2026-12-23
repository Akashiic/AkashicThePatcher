package com.akashic.thepatcher.module.steady;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.CRC32;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizons.angelica.glsm.ffp.FragmentKey;
import com.gtnewhorizons.angelica.glsm.ffp.ShaderCache;
import com.gtnewhorizons.angelica.glsm.ffp.VertexKey;

/**
 * Angelica draws each combination of states (fog, lights, texture, kind of vertex...) with a program for the graphics
 * card that it writes and links the first time that the combination is drawn: 10 to 15 ms on an Intel UHD, in the middle
 * of a frame, and a few dozen of them while a player looks around in a base. This keeps the list of the combinations
 * that this PC has drawn, and has Angelica make those programs at the next start, one at a time in the menus.
 */
public final class ShaderVariants {

    static final boolean ENABLED = SteadyFrames.enabled("shaderVariants");

    private static final String FILE = "cache/akashic-thepatcher/shader-variants-v1.txt";
    private static final int MOST = 600;
    private static final long FRAME_NS = 4000000L;
    private static final long SAVE_NS = 30000000000L;

    private static final Set<String> KNOWN = new LinkedHashSet<String>();
    private static ShaderCache cache;
    private static Iterator<String> waiting;
    private static boolean making;
    private static boolean changed;
    private static int made;
    private static long savedAt;

    private ShaderVariants() {}

    /** From ShaderCache.getOrCreate, just before it makes a program. */
    public static void created(ShaderCache from, long vertex, long[] fragment, int length) {
        if (!ENABLED) return;
        cache = from;
        if (making) return;
        final StringBuilder line = new StringBuilder(Long.toHexString(vertex));
        for (int i = 0; i < length; i++) line.append(' ').append(Long.toHexString(fragment[i]));
        if (KNOWN.size() < MOST && KNOWN.add(line.toString())) changed = true;
    }

    /** Start of a frame. */
    static void frame(boolean playing) {
        if (!ENABLED || cache == null) return;
        if (waiting == null) {
            // The first programs of the game itself are in the list too; Angelica answers at once for those.
            final List<String> old = read(new File(FILE));
            waiting = old.iterator();
            if (KNOWN.addAll(old)) changed = true;
            savedAt = System.nanoTime();
        }
        if (!playing && waiting.hasNext()) make();
        if (changed && System.nanoTime() - savedAt > SAVE_NS) save();
    }

    private static void make() {
        final long start = System.nanoTime();
        making = true;
        try {
            do {
                final String line = waiting.next();
                try {
                    final String[] words = line.split(" ");
                    final long[] fragment = new long[4];
                    for (int i = 1; i < words.length; i++) fragment[i - 1] = Long.parseUnsignedLong(words[i], 16);
                    cache.getOrCreate(Long.parseUnsignedLong(words[0], 16), fragment, words.length - 1);
                    made++;
                } catch (RuntimeException unusable) {
                    // The driver refuses it, or the line is damaged. Angelica makes it again if it is ever drawn.
                    KNOWN.remove(line);
                    changed = true;
                }
            } while (waiting.hasNext() && System.nanoTime() - start < FRAME_NS);
        } finally {
            making = false;
        }
        if (!waiting.hasNext()) BundleLog.info("Shader variants: " + made + " programs of earlier sessions ready.");
    }

    private static void save() {
        changed = false;
        savedAt = System.nanoTime();
        final List<String> lines = new ArrayList<String>(KNOWN.size() + 1);
        lines.add(layout());
        lines.addAll(KNOWN);
        final Thread writer = new Thread(() -> write(new File(FILE), lines), "Akashic-ShaderVariants");
        writer.setDaemon(true);
        writer.setPriority(Thread.MIN_PRIORITY);
        writer.start();
    }

    static synchronized void write(File file, List<String> lines) {
        try {
            Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
            final File part = new File(file.getPath() + ".part");
            Files.write(part.toPath(), lines, StandardCharsets.UTF_8);
            Files.move(part.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException error) {
            BundleLog.info("Shader variants: the list for the next start was not saved (" + error + ").");
        }
    }

    static List<String> read(File file) {
        final List<String> lines = new ArrayList<String>();
        if (!file.isFile()) return lines;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            // The numbers mean something else in an Angelica with other keys.
            if (!layout().equals(in.readLine())) return lines;
            for (String line; (line = in.readLine()) != null && lines.size() < MOST;) {
                if (line.matches("[0-9a-f]{1,16}( [0-9a-f]{1,16}){1,4}")) lines.add(line);
            }
        } catch (IOException error) {
            BundleLog.info("Shader variants: the list of earlier sessions cannot be read (" + error + ").");
        }
        return lines;
    }

    /** What the keys look like in this Angelica. */
    static String layout() {
        final CRC32 crc = new CRC32();
        for (Class<?> type : new Class<?>[] {VertexKey.class, FragmentKey.class}) {
            try (InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class")) {
                final byte[] buffer = new byte[8192];
                for (int n; in != null && (n = in.read(buffer)) > 0;) crc.update(buffer, 0, n);
            } catch (IOException unreadable) {
                return "unknown";
            }
        }
        return "keys " + Long.toHexString(crc.getValue());
    }
}
