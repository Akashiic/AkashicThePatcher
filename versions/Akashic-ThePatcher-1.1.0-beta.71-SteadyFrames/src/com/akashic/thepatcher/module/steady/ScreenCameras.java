package com.akashic.thepatcher.module.steady;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

import Reika.RotaryCraft.Base.TileEntity.RemoteControlMachine;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * The screen of RotaryCraft looks for the camera with its three colors in every block up to 64 away, 2.1 million places, each time
 * the game asks for its redstone signal (every 8 ticks). It meant to remember the answer, but the key of its map is an array, and
 * an array is only equal to itself: nothing was ever found there, and each camera found left one more entry.
 *
 * Here only the machines of the chunks in reach are looked at, and the answer serves for one second while the camera is still there
 * with the same colors. With several cameras of the same colors the first one in the mod's own order wins, as before. A click on the
 * screen always looks again. Chunks that are not loaded stay so; the mod used to load all of them.
 */
public final class ScreenCameras {

    static final int RANGE = 64;
    static final int TICKS = 20;

    /** Not final so that it can be compared inside one game. */
    static boolean enabled = SteadyFrames.enabled("screenCameras");
    /** How many searches there were, for the gate and the lab. */
    static int searches;

    private static final Map<TileEntity, Look> LOOKS = new WeakHashMap<>();

    private ScreenCameras() {}

    /** In the place of getCameraFromColors: where the camera is, or the screen's own place when there is none. Null while off. */
    public static int[] find(Object screen, World world) {
        if (!enabled) return null;
        final TileEntity te = (TileEntity) screen;
        final int[] here = {te.field_145851_c, te.field_145848_d, te.field_145849_e};
        final int[] colors = new int[3];
        for (int i = 0; i < 3; i++) {
            final ItemStack dye = ((IInventory) screen).func_70301_a(i);
            if (dye == null) return here;
            colors[i] = dye.func_77960_j();
        }
        final long now = world.func_82737_E();
        Look look;
        synchronized (LOOKS) {
            look = LOOKS.get(te);
        }
        if (look == null || !look.serves(world, colors, now)) {
            look = new Look(colors, now, search(te, world, colors));
            synchronized (LOOKS) {
                LOOKS.put(te, look);
            }
        }
        return look.camera == null ? here : look.camera.clone();
    }

    /** A player clicked on the screen: a camera placed a moment ago counts too. */
    public static void clicked(Object screen) {
        synchronized (LOOKS) {
            LOOKS.remove(screen);
        }
    }

    private static int[] search(TileEntity screen, World world, int[] colors) {
        searches++;
        final int x = screen.field_145851_c, y = screen.field_145848_d, z = screen.field_145849_e;
        TileEntity best = null;
        for (int cx = x - RANGE >> 4; cx <= x + RANGE >> 4; cx++) {
            for (int cz = z - RANGE >> 4; cz <= z + RANGE >> 4; cz++) {
                if (!world.func_72863_F().func_73149_a(cx, cz)) continue;
                for (Object each : world.func_72964_e(cx, cz).field_150816_i.values()) {
                    if (!fits(each, colors)) continue;
                    final TileEntity te = (TileEntity) each;
                    if (Math.abs(te.field_145851_c - x) <= RANGE && Math.abs(te.field_145848_d - y) <= RANGE
                        && Math.abs(te.field_145849_e - z) <= RANGE && (best == null || before(te, best))) {
                        best = te;
                    }
                }
            }
        }
        return best == null ? null : new int[] {best.field_145851_c, best.field_145848_d, best.field_145849_e};
    }

    private static boolean fits(Object te, int[] colors) {
        if (!(te instanceof RemoteControlMachine) || ((TileEntity) te).func_145837_r()) return false;
        final int[] its = ((RemoteControlMachine) te).colors;
        return its != null && its.length >= 3 && its[0] == colors[0] && its[1] == colors[1] && its[2] == colors[2];
    }

    private static boolean before(TileEntity a, TileEntity b) {
        if (a.field_145851_c != b.field_145851_c) return a.field_145851_c < b.field_145851_c;
        if (a.field_145848_d != b.field_145848_d) return a.field_145848_d < b.field_145848_d;
        return a.field_145849_e < b.field_145849_e;
    }

    private static final class Look {
        private final int[] colors;
        private final long made;
        final int[] camera;

        Look(int[] colors, long made, int[] camera) {
            this.colors = colors;
            this.made = made;
            this.camera = camera;
        }

        boolean serves(World world, int[] wanted, long now) {
            // The clock of a world can be set back.
            if (now < made || now - made >= TICKS || !Arrays.equals(colors, wanted)) return false;
            return camera == null || world.func_72863_F().func_73149_a(camera[0] >> 4, camera[2] >> 4)
                && fits(world.func_147438_o(camera[0], camera[1], camera[2]), wanted);
        }
    }
}
