package net.minecraft.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Gate shape: the casts and the untyped packet update of the vanilla class. Never shipped. */
public class DataWatcher {
    private final Map<Integer, WatchableObject> watched = new TreeMap<Integer, WatchableObject>();

    public void addObject(int id, Object value) { watched.put(id, new WatchableObject(id, value)); }
    public byte getWatchableObjectByte(int id) { return ((Byte) watched.get(id).getObject()).byteValue(); }
    public int getWatchableObjectInt(int id) { return ((Integer) watched.get(id).getObject()).intValue(); }
    public String getWatchableObjectString(int id) { return (String) watched.get(id).getObject(); }
    /** Vanilla updateWatchedObjectsFromList (S1C on the client) keeps whatever type the packet has, like this. */
    public void updateObject(int id, Object value) { watched.get(id).value = value; }
    public List getAllWatched() { return new ArrayList<WatchableObject>(watched.values()); }

    public static class WatchableObject {
        private final int id;
        Object value;
        WatchableObject(int id, Object value) { this.id = id; this.value = value; }
        public int getDataValueId() { return id; }
        public Object getObject() { return value; }
    }
}
