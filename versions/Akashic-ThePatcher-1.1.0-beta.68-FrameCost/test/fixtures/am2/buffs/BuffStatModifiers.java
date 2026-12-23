package am2.buffs;

import net.minecraft.entity.EntityLivingBase;

public class BuffStatModifiers {
    public int runs;

    public void applyStatModifiersBasedOnBuffs(EntityLivingBase entity) {
        runs++;
    }
}
