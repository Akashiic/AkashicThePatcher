package journeymap.common.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

import net.minecraft.world.chunk.Chunk;

/** The edges of the original: one that is already there backwards is crossed out, and what is left has to close. */
public class LoadedChunksToPoints {

    public static List<String> recalculateChunks(Collection<Chunk> chunks) {
        final Set<String> edges = new HashSet<>();
        synchronized (chunks) {
            for (Chunk chunk : chunks) {
                final int x = chunk.field_76635_g, z = chunk.field_76647_h;
                edge(edges, x, z, x + 1, z);
                edge(edges, x + 1, z, x + 1, z + 1);
                edge(edges, x + 1, z + 1, x, z + 1);
                edge(edges, x, z + 1, x, z);
            }
        }
        final List<String> outline = new ArrayList<>();
        while (!edges.isEmpty()) {
            final String first = edges.iterator().next();
            final String start = first.split(">")[0];
            String at = start;
            do {
                String next = null;
                for (String edge : edges) {
                    if (edge.startsWith(at + ">") && (next == null || edge.compareTo(next) < 0)) next = edge;
                }
                if (next == null) throw new NoSuchElementException();
                edges.remove(next);
                outline.add(next);
                at = next.split(">")[1];
            } while (!at.equals(start));
        }
        java.util.Collections.sort(outline);
        return outline;
    }

    private static void edge(Set<String> edges, int x0, int z0, int x1, int z1) {
        if (!edges.remove(x1 + "," + z1 + ">" + x0 + "," + z0)) edges.add(x0 + "," + z0 + ">" + x1 + "," + z1);
    }
}
