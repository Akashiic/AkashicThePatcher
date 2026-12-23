package com.denfop.tiles.mechanism;

import com.denfop.tiles.base.TileEntityElectricMachine;

/** The search of the mod; what follows it is noted down. */
public class TileEntityMagnet extends TileEntityElectricMachine {
    public int pulls;
    public int rests;

    @Override
    public void updateEntityServer() {
        super.updateEntityServer();
        int radius = 10;
        if (this.field_145850_b.field_73011_w.getWorldTime() % 10L == 0L) {
            for (int x = this.field_145851_c - radius; x <= this.field_145851_c + radius; x++) {
                for (int y = this.field_145848_d - radius; y <= this.field_145848_d + radius; y++) {
                    for (int z = this.field_145849_e - radius; z <= this.field_145849_e + radius; z++) {
                        if (this.field_145850_b.func_147438_o(x, y, z) != null
                            && this.field_145850_b.func_147438_o(x, y, z) instanceof TileEntityMagnet
                            && this.field_145850_b.func_147438_o(x, y, z) != this) {
                            return;
                        }
                    }
                }
            }
        }
        if (this.field_145850_b.field_73011_w.getWorldTime() % 10L == 0L) pulls++;
        if (this.field_145850_b.field_73011_w.getWorldTime() % 40L == 0L) rests++;
    }
}
