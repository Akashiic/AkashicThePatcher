package dev.akashic.framerate.mixins;

import com.akashic.thepatcher.module.framerate.ParticleMove;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

/** Adds an override of moveEntity to EntityFX; every particle that does not override it itself goes through here. */
@Mixin(value = EntityFX.class, remap = false)
public abstract class MixinEntityFXMove extends Entity {

    private MixinEntityFXMove(World world) {
        super(world);
    }

    @Override
    public void func_70091_d(double x, double y, double z) {
        final AxisAlignedBB box = this.field_70121_D;
        if (!ParticleMove.enabled || this.field_70145_X || this.field_70134_J || this.func_70041_e_()
            || !ParticleMove.isFree((EntityFX) (Object) this, this.field_70170_p, box, x, y, z)) {
            super.func_70091_d(x, y, z);
            return;
        }
        // What Entity.moveEntity leaves behind when nothing is hit.
        this.field_70139_V *= 0.4F;
        box.func_72317_d(x, y, z);
        this.field_70165_t = (box.field_72340_a + box.field_72336_d) / 2.0D;
        this.field_70163_u = box.field_72338_b + (double) this.field_70129_M - (double) this.field_70139_V;
        this.field_70161_v = (box.field_72339_c + box.field_72334_f) / 2.0D;
        this.field_70123_F = false;
        this.field_70124_G = false;
        this.field_70122_E = false;
        this.field_70132_H = false;
        this.func_70064_a(y, false);
    }
}
