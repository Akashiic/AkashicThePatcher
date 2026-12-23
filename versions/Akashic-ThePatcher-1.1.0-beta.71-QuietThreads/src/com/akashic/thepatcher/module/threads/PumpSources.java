package com.akashic.thepatcher.module.threads;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import Reika.ChromatiCraft.TileEntity.Acquisition.TileEntityTeleportationPump;
import Reika.DragonAPI.Instantiable.Data.Maps.CountMap;
import Reika.DragonAPI.Libraries.World.ReikaWorldHelper;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.world.World;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidBlock;

/**
 * The Teleportation Pump of ChromatiCraft makes a list of every liquid block up to 256 blocks away, at all heights, before it works,
 * and again each time its chunk is loaded. Beside an ocean that is some millions of blocks. The pump
 *
 *   kept four objects for each, more than 500 MB for one pump;
 *   mixed and sorted all of them in one tick when the list was complete;
 *   took the first one out of the list, which moves all the others, for each block it pumped;
 *   when loaded, looked at 8 million positions per tick, and loaded or generated a thousand chunks in the first one.
 *
 * This list keeps one number for each block, by height. The first one is a block at random from the highest layer, as it was after
 * the mixing and sorting. The search goes chunk by chunk, so each chunk is asked for once and not once for each height, skips the
 * empty parts, and stops for the tick after 10 ms, for all pumps together, with one chunk per tick at least. A new pump takes
 * about as long as before, some 230 ticks or more; a loaded one is ready as soon as the time allows.
 *
 * It is also a list for others: AkashicChromaticExpansion looks at the first source, drops it when its liquid is gone, and joins the
 * lists of equal liquids of different mods. A joined list is pumped from the top too. Only the thread of the server comes here.
 */
public final class PumpSources extends ArrayList<Object> {

    private static final long TICK_NS = TimeUnit.MILLISECONDS.toNanos(Integer.getInteger("akashic.quietThreads.pumpMs", 10));
    private static final int HEIGHT = 256;
    private static long tick = -1, spent;

    /** The lists of a pump by liquid. A liquid without a list gets one, so that nobody puts a plain one there. */
    public static final class Lists extends HashMap<Object, Object> {

        @Override
        public Object get(Object liquid) {
            Object list = super.get(liquid);
            if (list == null && liquid instanceof Fluid) put(liquid, list = new PumpSources());
            return list;
        }

        /** As if the lists made above, when nothing was put in them, were not there. */
        @Override
        public boolean isEmpty() {
            for (Object list : values()) if (!((List<?>) list).isEmpty()) return false;
            return true;
        }
    }

    /** Where a pump is in its search. */
    public static final class Search {
        final int x, z, range, west, north, columns, rows;
        int done;

        Search(int x, int z, int range) {
            this.x = x;
            this.z = z;
            this.range = range;
            west = x - range >> 4;
            north = z - range >> 4;
            columns = (x + range >> 4) - west + 1;
            rows = (z + range >> 4) - north + 1;
        }
    }

    /** The blocks with the same liquid and amount. */
    private static final class Part {
        final FluidStack fluid;
        final int west, north, side;
        final int[][] layers = new int[HEIGHT][];
        final int[] counts = new int[HEIGHT];

        Part(FluidStack fluid, int west, int north, int side) {
            this.fluid = fluid;
            this.west = west;
            this.north = north;
            this.side = side;
        }

        boolean holds(FluidStack other, int west, int north, int side) {
            return fluid.getFluid() == other.getFluid() && fluid.amount == other.amount && this.west == west && this.north == north
                && this.side == side && (fluid.tag == null ? other.tag == null : fluid.tag.equals(other.tag));
        }

        void room(int y, int more) {
            final int[] layer = layers[y];
            if (layer == null) layers[y] = new int[Math.max(more, 64)];
            else if (counts[y] + more > layer.length) layers[y] = Arrays.copyOf(layer, Math.max(counts[y] + more, layer.length + (layer.length >> 1)));
        }

        Object source(int y, int at) {
            return TileEntityTeleportationPump.akashic$source(west + at / side, y, north + at % side, fluid);
        }
    }

    private final Random random = new Random();
    private final List<Part> parts = new ArrayList<>(1);
    /** All of them, with the first one, which is no longer in its part. */
    private int total;
    private int top = -1;
    private Object first;
    private Part firstPart;
    private int firstY, firstAt;

    private PumpSources() {
        super(0);
    }

    /** One step of the search, in place of the look at one layer. @return the search to keep, null when it is complete */
    public static Search step(Search search, HashMap<?, ?> fluids, CountMap<Fluid> counts, World world, int x, int z, int range, boolean fast) {
        Search now = search;
        // Another range: the pump emptied its lists and starts again.
        if (now == null || now.range != range) now = new Search(x, z, range);
        final long time = world.func_82737_E();
        if (time != tick) {
            tick = time;
            spent = 0;
        } else if (fast && spent >= TICK_NS) {
            return now;
        }
        final int chunks = now.columns * now.rows;
        final int most = fast ? chunks : (chunks + HEIGHT - 1) / HEIGHT;
        final long start = System.nanoTime();
        for (int n = 0; now.done < chunks && (n == 0 || n < most && spent + System.nanoTime() - start < TICK_NS); n++) {
            look(now, fluids, counts, world, now.west + now.done % now.columns, now.north + now.done / now.columns);
            now.done++;
        }
        spent += System.nanoTime() - start;
        return now.done < chunks ? now : null;
    }

    /** The height that the pump looks at, for the pump: after 255 it is ready. */
    public static int height(Search search) {
        return search == null ? HEIGHT - 1 : Math.min(HEIGHT - 2, (int) ((long) search.done * HEIGHT / (search.columns * search.rows)));
    }

    private static void look(Search search, HashMap<?, ?> fluids, CountMap<Fluid> counts, World world, int chunkX, int chunkZ) {
        final int fromX = Math.max(search.x - search.range, chunkX << 4), toX = Math.min(search.x + search.range, (chunkX << 4) + 15);
        final int fromZ = Math.max(search.z - search.range, chunkZ << 4), toZ = Math.min(search.z + search.range, (chunkZ << 4) + 15);
        final int west = search.x - search.range, north = search.z - search.range, side = search.range * 2 + 1;
        for (ExtendedBlockStorage part : world.func_72964_e(chunkX, chunkZ).func_76587_i()) {
            if (part == null) continue;
            final int bottom = part.func_76662_d();
            for (int y = 0; y < 16; y++) for (int z = fromZ; z <= toZ; z++) for (int x = fromX; x <= toX; x++) {
                final Block block = part.func_150819_a(x & 15, y, z & 15);
                if (!(block instanceof BlockLiquid) && !(block instanceof IFluidBlock)) continue;
                FluidStack fluid = ReikaWorldHelper.getDrainableFluid(world, x, bottom + y, z);
                if (fluid == null) continue;
                fluid = fluid.copy();
                if (fluid.getFluid() == FluidRegistry.WATER) fluid.amount /= 10;
                if (fluid.amount <= 0) continue;
                ((PumpSources) fluids.get(fluid.getFluid())).put(fluid, west, north, side, bottom + y, (x - west) * side + z - north);
                counts.increment(fluid.getFluid(), fluid.amount);
            }
        }
    }

    private Part part(FluidStack fluid, int west, int north, int side) {
        for (Part part : parts) if (part.holds(fluid, west, north, side)) return part;
        final Part part = new Part(fluid, west, north, side);
        parts.add(part);
        return part;
    }

    private void put(FluidStack fluid, int west, int north, int side, int y, int at) {
        final Part part = part(fluid, west, north, side);
        part.room(y, 1);
        part.layers[y][part.counts[y]++] = at;
        total++;
        top = Math.max(top, y);
    }

    /** In place of Collections.shuffle and Collections.sort: there is nothing left to do. */
    public static void shuffle(List<?> list) {}

    public static void sort(List<?> list, Comparator<?> order) {}

    /** The first one is a block at random from the highest layer, and stays the first until remove. */
    @Override
    public Object get(int index) {
        if (index < 0 || index >= total) throw new IndexOutOfBoundsException(index + " of " + total);
        if (first == null) {
            int here;
            while ((here = layer(top)) == 0) top--;
            int chosen = random.nextInt(here);
            for (Part part : parts) {
                final int count = part.counts[top];
                if (chosen >= count) {
                    chosen -= count;
                    continue;
                }
                final int[] layer = part.layers[top];
                firstPart = part;
                firstY = top;
                firstAt = layer[chosen];
                first = part.source(firstY, firstAt);
                layer[chosen] = layer[count - 1];
                if ((part.counts[top] = count - 1) == 0) part.layers[top] = null;
                break;
            }
        }
        return index == 0 ? first : all().get(index);
    }

    private int layer(int y) {
        int count = 0;
        for (Part part : parts) count += part.counts[y];
        return count;
    }

    @Override
    public Object remove(int index) {
        if (index != 0) throw new UnsupportedOperationException("only the first source");
        final Object removed = get(0);
        first = null;
        total--;
        return removed;
    }

    @Override
    public boolean addAll(Collection<?> others) {
        if (!(others instanceof PumpSources)) throw new UnsupportedOperationException("only the sources of a pump");
        final PumpSources other = (PumpSources) others;
        if (other.total == 0) return false;
        // Its first one goes back to the others.
        if (other.first != null) other.giveBack();
        for (Part from : other.parts) {
            final Part to = part(from.fluid, from.west, from.north, from.side);
            for (int y = 0; y < HEIGHT; y++) {
                final int count = from.counts[y];
                if (count == 0) continue;
                to.room(y, count);
                System.arraycopy(from.layers[y], 0, to.layers[y], to.counts[y], count);
                to.counts[y] += count;
                total += count;
                top = Math.max(top, y);
            }
        }
        return true;
    }

    private void giveBack() {
        first = null;
        firstPart.room(firstY, 1);
        firstPart.layers[firstY][firstPart.counts[firstY]++] = firstAt;
        top = Math.max(top, firstY);
    }

    @Override
    public boolean isEmpty() {
        return total == 0;
    }

    @Override
    public int size() {
        return total;
    }

    @Override
    public void clear() {
        parts.clear();
        first = null;
        firstPart = null;
        total = 0;
        top = -1;
    }

    /** All of them as objects, from the top. Nothing in the pack asks for it. */
    private List<Object> all() {
        final List<Object> all = new ArrayList<>(total);
        if (first != null) all.add(first);
        for (int y = top; y >= 0; y--) for (Part part : parts) for (int i = 0; i < part.counts[y]; i++) all.add(part.source(y, part.layers[y][i]));
        return all;
    }

    @Override
    public Iterator<Object> iterator() {
        return all().iterator();
    }

    @Override
    public Object[] toArray() {
        return all().toArray();
    }

    @Override
    public <T> T[] toArray(T[] array) {
        return all().toArray(array);
    }
}
