package com.denfop.events;

import com.denfop.Config;
import com.denfop.utils.NBTData;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MathHelper;
import net.minecraftforge.event.entity.living.LivingEvent;

public class IUEventHandler {
    public void UpdateNightVision(LivingEvent.LivingUpdateEvent event) {
        if (Config.nightvision) {
            if (!(event.entityLiving instanceof EntityPlayer)) return;
            final EntityPlayer player = (EntityPlayer) event.entity;
            final int x = MathHelper.func_76128_c(player.field_70165_t);
            final int z = MathHelper.func_76128_c(player.field_70161_v);
            final int y = MathHelper.func_76128_c(player.field_70163_u);
            final int light = player.field_70170_p.func_72957_l(x, y, z);
            final NBTData data = NBTData.getOrCreateNbtData1(player);
            if (data.func_74767_n("isNightVision") && (player.field_70163_u < 60.0 || light < 8 || !player.field_70170_p.func_72935_r())) {
                player.func_70690_d(new PotionEffect(Potion.field_76439_r.field_76415_H, 300, 0, true));
            }
        }
    }
}
