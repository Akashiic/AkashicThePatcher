package Reika.DragonAPI.Libraries.World;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidBlock;

public final class ReikaWorldHelper {
    /** A liquid of a mod, with its own amount; an amount below zero is a block that cannot be drained. */
    public static final class Pool extends Block implements IFluidBlock {
        public final Fluid fluid;
        public final int amount;

        public Pool(Fluid fluid, int amount) {
            this.fluid = fluid;
            this.amount = amount;
        }
    }

    public static FluidStack getDrainableFluid(World world, int x, int y, int z) {
        final Block block = world.func_147439_a(x, y, z);
        if (block instanceof Pool) return ((Pool) block).amount < 0 ? null : new FluidStack(((Pool) block).fluid, ((Pool) block).amount);
        return block instanceof BlockLiquid ? new FluidStack(FluidRegistry.WATER, 1000) : null;
    }
}
