package net.minecraft.entity;

import net.minecraft.world.World;

/** Gate shape (MCP names): beta.43's, with the vanilla flags in the data watcher. Never shipped. */
public abstract class Entity {
    private static int nextId = 1;
    private final int entityId = nextId++;
    public World worldObj;
    public Entity riddenByEntity, ridingEntity;
    public boolean isDead;
    public int ticksExisted;
    public double posX, posY, posZ, prevPosX, prevPosY, prevPosZ, lastTickPosX, lastTickPosY, lastTickPosZ;
    public double motionX, motionY, motionZ;
    public float rotationYaw, rotationPitch, prevRotationYaw, prevRotationPitch;
    public int vanillaTicks;
    protected final DataWatcher dataWatcher = new DataWatcher();

    protected Entity() {
        dataWatcher.addObject(0, Byte.valueOf((byte) 0));
        dataWatcher.addObject(1, Short.valueOf((short) 300));
    }

    public DataWatcher getDataWatcher() { return dataWatcher; }
    public int getEntityId() { return entityId; }
    public boolean isInvisible() { return (dataWatcher.getWatchableObjectByte(0) & 1 << 5) != 0; }
    public boolean isInvisibleToPlayer(net.minecraft.entity.player.EntityPlayer player) { return isInvisible(); }
    public boolean isInRangeToRender3d(double x, double y, double z) { return true; }
    public void onUpdate() { vanillaTicks++; }
}
