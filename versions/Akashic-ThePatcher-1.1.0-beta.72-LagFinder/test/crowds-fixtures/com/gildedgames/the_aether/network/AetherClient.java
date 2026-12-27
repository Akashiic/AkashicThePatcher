package com.gildedgames.the_aether.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What the game of one player knows. */
public class AetherClient {
    public static final List<AetherClient> ALL = new ArrayList<>();

    /** By the id of the players it sees: halo, glow, cape, poison, dialogue. */
    public final Map<Integer, int[]> players = new TreeMap<>();
    public int day = -1, cycle = -1;

    public void sees(int id) {
        players.put(id, new int[5]);
    }

    /** It counts the poison on its own too. */
    public void tick() {
        for (int[] state : players.values()) if (state[3] > 0) state[3]--;
    }
}
