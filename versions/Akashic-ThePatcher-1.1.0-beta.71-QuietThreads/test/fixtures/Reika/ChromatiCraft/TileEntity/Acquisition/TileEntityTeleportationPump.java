package Reika.ChromatiCraft.TileEntity.Acquisition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Random;

import Reika.DragonAPI.Instantiable.Data.Maps.CountMap;
import Reika.DragonAPI.Libraries.World.ReikaWorldHelper;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/** The tick of the pump of ChromatiCraft, with a tank that takes everything and energy that does not end. */
public class TileEntityTeleportationPump {
    private static final Random rand = new Random(3);
    private static final Comparator<FluidSource> comparator = new Comparator<FluidSource>() {
        @Override
        public int compare(FluidSource o1, FluidSource o2) {
            return o2.y - o1.y;
        }
    };

    private HashMap<Fluid, ArrayList<FluidSource>> fluids = new HashMap<>();
    private CountMap<Fluid> counts = new CountMap<>();
    public Fluid selected;
    public boolean scanning = true, fastscan;
    private int scanY;
    public int range = 256, age;
    public final ArrayList<int[]> pumped = new ArrayList<>();

    public void updateEntity(World world, int x, int y, int z, int meta) {
        if (!world.field_72995_K) {
            int boost = (int) Math.ceil(getRange() / 256.0F);
            if (boost == 1 && !scanning && fluids.isEmpty() && age == 0) fastscan = true;
            if (!scanning && !fastscan) {
                if (selected != null) {
                    ArrayList<FluidSource> li = fluids.get(selected);
                    if (li != null && !li.isEmpty()) {
                        FluidSource src = li.get(0);
                        if (src.matchInWorld(world)) {
                            pumped.add(new int[] {src.x, src.y, src.z, src.fluid.amount});
                            world.set(src.x, src.y, src.z, null);
                            li.remove(0);
                            counts.increment(selected, -src.fluid.amount);
                        }
                    }
                }
            } else {
                for (int n = rand.nextInt(boost); n == 0 || fastscan && n < 32; n++) {
                    int r = getRange();
                    for (int i = -r; i <= r; i++) {
                        for (int k = -r; k <= r; k++) {
                            int dx = x + i;
                            int dy = scanY;
                            int dz = z + k;
                            Block b = world.func_147439_a(dx, dy, dz);
                            FluidStack fs = getDrainableFluid(world, dx, dy, dz);
                            if (fs != null) addFluidBlock(dx, dy, dz, fs);
                        }
                    }
                    scanY++;
                    if (scanY > 255) {
                        scanning = false;
                        fastscan = false;
                        for (ArrayList<FluidSource> li : fluids.values()) {
                            Collections.shuffle(li);
                            Collections.sort(li, comparator);
                        }
                    }
                }
            }
        }
        age++;
    }

    private FluidStack getDrainableFluid(World world, int x, int y, int z) {
        FluidStack ret = ReikaWorldHelper.getDrainableFluid(world, x, y, z);
        if (ret == null) return null;
        ret = ret.copy();
        if (ret.getFluid() == FluidRegistry.WATER) ret.amount /= 10;
        return ret.amount > 0 ? ret : null;
    }

    private void addFluidBlock(int x, int y, int z, FluidStack fs) {
        Fluid f = fs.getFluid();
        ArrayList<FluidSource> li = fluids.get(f);
        if (li == null) {
            li = new ArrayList<>();
            fluids.put(f, li);
            counts.set(f, 0);
        }
        li.add(new FluidSource(x, y, z, fs));
        counts.increment(f, fs.amount);
    }

    public int getRange() {
        return range;
    }

    public void range(int now) {
        range = now;
        scanY = 0;
        fluids.clear();
        counts.clear();
    }

    /** For the test, which does what AkashicChromaticExpansion does. */
    public HashMap<?, ?> fluids() {
        return fluids;
    }

    public CountMap<Fluid> counts() {
        return counts;
    }

    public int height() {
        return scanY;
    }

    public static int[] place(Object source) {
        final FluidSource src = (FluidSource) source;
        return new int[] {src.x, src.y, src.z, src.fluid.amount};
    }

    private static class FluidSource {
        private final int x, y, z;
        private final FluidStack fluid;

        private FluidSource(int x, int y, int z, FluidStack fs) {
            this.x = x;
            this.y = y;
            this.z = z;
            fluid = fs;
        }

        public boolean matchInWorld(World world) {
            final FluidStack now = ReikaWorldHelper.getDrainableFluid(world, x, y, z);
            return now != null && now.getFluid() == fluid.getFluid();
        }
    }
}
