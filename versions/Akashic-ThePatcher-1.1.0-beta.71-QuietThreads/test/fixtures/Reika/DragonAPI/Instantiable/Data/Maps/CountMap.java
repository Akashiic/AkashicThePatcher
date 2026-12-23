package Reika.DragonAPI.Instantiable.Data.Maps;

import java.util.HashMap;

public class CountMap<V> {
    private final HashMap<V, Integer> data = new HashMap<>();

    public void increment(V key, int num) {
        data.merge(key, num, Integer::sum);
    }

    public void set(V key, int num) {
        data.put(key, num);
    }

    public int get(V key) {
        return data.getOrDefault(key, 0);
    }

    public void clear() {
        data.clear();
    }
}
