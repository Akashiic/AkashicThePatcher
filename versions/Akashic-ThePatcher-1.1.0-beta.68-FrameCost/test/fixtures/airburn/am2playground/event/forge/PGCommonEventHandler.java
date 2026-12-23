package airburn.am2playground.event.forge;

import airburn.am2playground.preloader.IndependentCompatibilityTransform;
import net.minecraft.item.ItemStack;

/** Same call as AM2 PlayGround's, made for each living entity and tick. */
public class PGCommonEventHandler {
    public ItemStack onLivingUpdate(Object properties, Object kind) {
        return IndependentCompatibilityTransform.filterBlockedTickContingency(properties, kind);
    }
}
