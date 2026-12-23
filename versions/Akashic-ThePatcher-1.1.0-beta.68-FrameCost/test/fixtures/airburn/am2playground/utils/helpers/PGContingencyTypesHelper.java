package airburn.am2playground.utils.helpers;

import net.minecraft.item.ItemStack;

public class PGContingencyTypesHelper {
    public static ItemStack found;

    public static ItemStack getIfHasContingency(String properties, Integer kind) {
        return "spell".equals(properties) ? found : null;
    }
}
