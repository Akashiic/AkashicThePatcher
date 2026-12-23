package Reika.DragonAPI.Instantiable.Data.Maps;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class MultiMap<K, V> {
    private final Map<K, Collection<V>> data = new HashMap<>();

    public boolean isEmpty() {
        return data.isEmpty();
    }

    public Collection<V> get(K key) {
        return data.get(key);
    }

    public void addValue(K key, V value) {
        data.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
    }

    public void clear() {
        data.clear();
    }
}
