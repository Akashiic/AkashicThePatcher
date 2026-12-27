package ic2.core;

import net.minecraft.entity.EntityLivingBase;

public class Platform {
    public boolean isSimulating() {
        return true;
    }

    public void removePotion(EntityLivingBase entity, int potion) {
        entity.func_82170_o(potion);
    }
}
