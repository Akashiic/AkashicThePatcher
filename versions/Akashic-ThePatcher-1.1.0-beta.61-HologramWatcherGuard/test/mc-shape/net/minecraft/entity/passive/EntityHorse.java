package net.minecraft.entity.passive;

/** Gate shape: name, name shown and age come from the data watcher, as in vanilla. Never shipped. */
public class EntityHorse extends net.minecraft.entity.EntityAgeable {
    public boolean akashic$hologram;

    public EntityHorse() {
        dataWatcher.addObject(10, "");
        dataWatcher.addObject(11, Byte.valueOf((byte) 0));
        dataWatcher.addObject(12, Integer.valueOf(0));
    }

    @Override
    public int getGrowingAge() { return dataWatcher.getWatchableObjectInt(12); }
    @Override
    public String getCustomNameTag() { return dataWatcher.getWatchableObjectString(10); }
    @Override
    public boolean getAlwaysRenderNameTagForRender() { return dataWatcher.getWatchableObjectByte(11) == 1; }
}
