package mekanism.client.render;

import codechicken.lib.colour.Colour;
import codechicken.lib.render.CCModel;
import codechicken.lib.vec.Vector3;
import mekanism.common.multipart.PartMechanicalPipe;
import mekanism.common.multipart.PartPressurizedTube;
import mekanism.common.multipart.PartThermodynamicConductor;
import mekanism.common.multipart.PartUniversalCable;
import net.minecraft.util.IIcon;

/** Counts what the original would draw. */
public class RenderPartTransmitter {
    public int originals;

    public void renderContents(PartUniversalCable cable, Vector3 at) {
        originals++;
    }

    public void renderContents(PartThermodynamicConductor conductor, Vector3 at) {
        originals++;
    }

    public void renderContents(PartMechanicalPipe pipe, Vector3 at) {
        originals++;
    }

    public void renderContents(PartPressurizedTube tube, Vector3 at) {
        originals++;
    }

    public void renderTransparency(IIcon icon, CCModel model, Colour colour) {}
}
