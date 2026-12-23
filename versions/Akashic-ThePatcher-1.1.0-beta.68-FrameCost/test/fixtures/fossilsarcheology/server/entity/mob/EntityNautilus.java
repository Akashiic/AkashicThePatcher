package fossilsarcheology.server.entity.mob;

import fossilsarcheology.server.entity.EntityFishBase;
import net.minecraft.world.World;

public class EntityNautilus extends EntityFishBase {
    public EntityNautilus(World world) {
        super(world);
    }

    @Override
    public boolean func_70601_bi() {
        return field_70163_u > 0;
    }
}
