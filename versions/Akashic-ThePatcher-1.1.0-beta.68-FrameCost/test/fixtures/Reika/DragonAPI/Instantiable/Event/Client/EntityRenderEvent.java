package Reika.DragonAPI.Instantiable.Event.Client;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;

public class EntityRenderEvent {
    public static void fire(Render r, Entity e, double par2, double par4, double par6, float par8, float par9) {
        r.func_76986_a(e, par2, par4, par6, par8, par9);
    }
}
