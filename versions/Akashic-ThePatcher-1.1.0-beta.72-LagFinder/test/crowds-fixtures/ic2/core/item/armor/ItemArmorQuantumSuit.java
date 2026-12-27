package ic2.core.item.armor;

import ic2.core.IC2;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

public class ItemArmorQuantumSuit {
    public int energy = 100000;

    private boolean use() {
        return --energy >= 0;
    }

    public void onArmorTick(World world, EntityPlayer player, ItemStack itemStack) {
        if (player.nightVision && IC2.platform.isSimulating() && use()) {
            final int x = MathHelper.func_76128_c(player.field_70165_t);
            final int z = MathHelper.func_76128_c(player.field_70161_v);
            final int y = MathHelper.func_76128_c(player.field_70163_u);
            final int light = player.field_70170_p.func_72957_l(x, y, z);
            if (light > 8) {
                IC2.platform.removePotion(player, Potion.field_76439_r.field_76415_H);
                player.func_70690_d(new PotionEffect(Potion.field_76440_q.field_76415_H, 100, 0, true));
            } else {
                IC2.platform.removePotion(player, Potion.field_76440_q.field_76415_H);
                player.func_70690_d(new PotionEffect(Potion.field_76439_r.field_76415_H, 300, 0, true));
            }
        }
    }
}
