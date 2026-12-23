package Reika.DragonAPI.Libraries.World;

import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

public final class ReikaWorldHelper {
    public static native FluidStack getDrainableFluid(World world, int x, int y, int z);
}
