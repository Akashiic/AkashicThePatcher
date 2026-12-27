package electroblob.wizardry;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

public class WizardryUtilities {

    public static int searches;

    public static MovingObjectPosition standardEntityRayTrace(World world, EntityLivingBase entity, double range) {
        searches++;
        return new MovingObjectPosition();
    }
}
