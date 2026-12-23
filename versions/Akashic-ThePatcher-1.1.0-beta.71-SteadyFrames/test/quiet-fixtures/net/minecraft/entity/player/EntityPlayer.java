package net.minecraft.entity.player;

import net.minecraft.nbt.NBTTagCompound;

public class EntityPlayer {
    private final NBTTagCompound data = new NBTTagCompound();

    public NBTTagCompound getEntityData() {
        return data;
    }
}
