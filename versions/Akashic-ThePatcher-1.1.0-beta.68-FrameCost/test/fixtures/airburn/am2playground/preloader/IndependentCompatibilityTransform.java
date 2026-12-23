package airburn.am2playground.preloader;

import airburn.am2playground.utils.helpers.PGContingencyTypesHelper;
import net.minecraft.item.ItemStack;

public class IndependentCompatibilityTransform {
    public static int calls;

    public static ItemStack filterBlockedTickContingency(Object properties, Object kind) {
        calls++;
        return PGContingencyTypesHelper.getIfHasContingency((String) properties, (Integer) kind);
    }
}
