package fossilsarcheology.server.entity;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.world.World;

public class EntityFishBase extends EntityAnimal {
    public int searches;
    /** Itself, when there is no other. */
    public EntityFishBase other;

    public EntityFishBase(World world) {
        super(world);
    }

    public EntityFishBase getClosestMate() {
        searches++;
        return other == null ? this : other;
    }

    /** The end of the original's onUpdate: it asks for the mate again after its own age has changed. */
    public boolean mate() {
        if (getClosestMate() != null && func_70874_b() == 0 && getClosestMate().func_70874_b() == 0
            && !field_70170_p.field_72995_K) {
            func_70873_a(12000);
            getClosestMate().func_70873_a(12000);
            return true;
        }
        return false;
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
