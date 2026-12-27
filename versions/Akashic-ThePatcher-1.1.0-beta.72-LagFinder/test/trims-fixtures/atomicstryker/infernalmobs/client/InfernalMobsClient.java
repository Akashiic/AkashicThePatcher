package atomicstryker.infernalmobs.client;

import net.minecraft.entity.Entity;

public class InfernalMobsClient {

    public static int searches;
    public static Entity there;

    public Entity getEntityCrosshairOver(float partial, net.minecraft.client.Minecraft mc) {
        searches++;
        for (int i = 0; i < 3; i++) {
            if (i == 1 && there == null) return null;
        }
        return there;
    }
}
