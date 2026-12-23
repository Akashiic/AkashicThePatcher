package Reika.ChromatiCraft.Registry;

import Reika.ChromatiCraft.API.AbilityAPI.Ability;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

public class Chromabilities {
    public static boolean enabledOn(EntityPlayer ep, Ability a) {
        if (ep == null) return false;
        final NBTTagCompound nbt = ep.getEntityData();
        final NBTTagCompound abilities = nbt.func_74775_l("chromabilities");
        return abilities != null && abilities.func_74767_n(a.getID());
    }
}
