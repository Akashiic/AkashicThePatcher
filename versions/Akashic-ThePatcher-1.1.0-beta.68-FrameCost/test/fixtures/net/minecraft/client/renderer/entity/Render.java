package net.minecraft.client.renderer.entity;

import com.gtnewhorizons.angelica.mixins.interfaces.IBatchEligibility;

import net.minecraft.entity.Entity;

/** With the field that Angelica adds. */
public abstract class Render implements IBatchEligibility {
    private byte state;

    public abstract void func_76986_a(Entity entity, double x, double y, double z, float yaw, float partialTicks);

    @Override
    public byte angelica$batchState() {
        return state;
    }

    @Override
    public void angelica$setBatchState(byte state) {
        this.state = state;
    }
}
