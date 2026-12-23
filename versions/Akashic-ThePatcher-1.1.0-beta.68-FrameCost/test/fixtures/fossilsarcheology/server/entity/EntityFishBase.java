package fossilsarcheology.server.entity;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.world.World;

public class EntityFishBase extends EntityAnimal {
    public int searches;

    public EntityFishBase(World world) {
        super(world);
    }

    public EntityFishBase getClosestMate() {
        searches++;
        return this;
    }

    @Override
    public boolean func_70601_bi() {
        return true;
    }

    @Override
    public EntityAgeable func_90011_a(EntityAgeable other) {
        return null;
    }
}
