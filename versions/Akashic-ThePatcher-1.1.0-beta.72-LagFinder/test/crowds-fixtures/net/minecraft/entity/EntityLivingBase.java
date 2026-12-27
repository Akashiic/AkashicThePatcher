package net.minecraft.entity;

import java.util.Map;
import java.util.TreeMap;

import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

public class EntityLivingBase extends Entity {
    public final Map<Integer, PotionEffect> effects = new TreeMap<>();
    /** Messages about effects. */
    public int sent;

    public PotionEffect func_70660_b(Potion potion) {
        return effects.get(potion.field_76415_H);
    }

    public void func_70690_d(PotionEffect effect) {
        final PotionEffect active = effects.get(effect.id);
        if (active == null) effects.put(effect.id, effect);
        else active.func_76452_a(effect);
        sent++;
    }

    public void func_82170_o(int id) {
        if (effects.remove(id) != null) sent++;
    }

    public void tickEffects() {
        effects.values().removeIf(effect -> --effect.duration <= 0);
    }

    public boolean func_70089_S() {
        return true;
    }
}
