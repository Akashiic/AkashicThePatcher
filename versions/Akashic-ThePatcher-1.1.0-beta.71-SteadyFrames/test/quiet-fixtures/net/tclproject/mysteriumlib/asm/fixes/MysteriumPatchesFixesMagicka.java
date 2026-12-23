package net.tclproject.mysteriumlib.asm.fixes;

import java.util.HashMap;
import java.util.Map;

import am2.AMEventHandler;
import net.minecraft.tileentity.TileEntity;

public class MysteriumPatchesFixesMagicka {
    public static int texts;
    private static final Map<String, Integer> tileticks = new HashMap<>();

    public static boolean hasWorldObj(TileEntity te) {
        if (te.func_145831_w() != null) {
            final String tile = te.field_145851_c + "_" + te.field_145848_d + "_" + te.field_145849_e;
            texts++;
            if (AMEventHandler.slowedTiles.containsKey(tile)) {
                tileticks.merge(tile, 1, Integer::sum);
                if (tileticks.get(tile) % AMEventHandler.slowedTiles.get(tile) != 0) return false;
            }
        }
        return te.func_145831_w() != null;
    }
}
