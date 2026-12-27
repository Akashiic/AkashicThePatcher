package mekanism.client.render;

import mekanism.api.MekanismAPI;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;

public class RenderTickHandler {

    public boolean tickEnd() {
        final EntityPlayer player = Minecraft.func_71410_x().field_71439_g;
        final MovingObjectPosition pos = player.func_70614_a(40.0, 1.0F);
        return pos != null && MekanismAPI.debug;
    }
}
