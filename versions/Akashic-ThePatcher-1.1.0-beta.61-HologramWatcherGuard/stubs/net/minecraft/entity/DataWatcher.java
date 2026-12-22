package net.minecraft.entity;
/** Shape only (MCP names). Never shipped. */
public class DataWatcher {
    public byte getWatchableObjectByte(int id) { return 0; }
    public void updateObject(int id, Object value) {}
    public java.util.List getAllWatched() { return null; }
    public static class WatchableObject {
        public int getDataValueId() { return 0; }
        public Object getObject() { return null; }
    }
}
