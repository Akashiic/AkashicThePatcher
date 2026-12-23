package com.akashic.thepatcher.module.threads;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

/** Two questions that are asked for each machine, on each tick or frame. */
public final class Shortcuts {

    private Shortcuts() {}

    /** The tile's own answer, which Ars Magica 2 replaces for the tiles it slows down. */
    public static boolean hasWorld(TileEntity tile) {
        return tile.func_145831_w() != null;
    }

    /** getCompoundTag, but null and not a new one when there is none. */
    public static NBTTagCompound compound(NBTTagCompound tag, String name) {
        return tag.func_150297_b(name, 10) ? tag.func_74775_l(name) : null;
    }
}
