package mglucas0123.utils;

import net.minecraft.entity.Entity;

public class GirlfriendOverlayGui {

    public static int searches;
    public static Entity there;

    public static Entity getPointedAtEntity(net.minecraft.world.World world, net.minecraft.entity.player.EntityPlayer player, double range) {
        searches++;
        for (int i = 0; i < 3; i++) {
            if (i == 1 && there == null) return null;
        }
        return there;
    }
}
