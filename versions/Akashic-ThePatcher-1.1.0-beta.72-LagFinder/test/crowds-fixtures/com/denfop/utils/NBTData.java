package com.denfop.utils;

import net.minecraft.entity.player.EntityPlayer;

public class NBTData {
    private final EntityPlayer player;

    private NBTData(EntityPlayer player) {
        this.player = player;
    }

    public static NBTData getOrCreateNbtData1(EntityPlayer player) {
        return new NBTData(player);
    }

    public boolean func_74767_n(String name) {
        return player.nightVision;
    }
}
