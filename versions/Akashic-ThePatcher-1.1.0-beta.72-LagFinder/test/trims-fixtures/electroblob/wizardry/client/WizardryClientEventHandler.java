package electroblob.wizardry.client;

import electroblob.wizardry.WizardryUtilities;
import electroblob.wizardry.item.ItemWand;

import net.minecraft.client.Minecraft;
import net.minecraft.util.MovingObjectPosition;

public class WizardryClientEventHandler {

    /** Whether the pointer over the creature is drawn. */
    public boolean onRenderLivingEvent() {
        final Minecraft mc = Minecraft.func_71410_x();
        final MovingObjectPosition ray = WizardryUtilities.standardEntityRayTrace(mc.field_71441_e, mc.field_71439_g, 16.0);
        return mc.field_71439_g.func_70093_af() && mc.field_71439_g.func_70694_bm() != null
            && mc.field_71439_g.func_70694_bm().func_77973_b() instanceof ItemWand && ray != null;
    }
}
