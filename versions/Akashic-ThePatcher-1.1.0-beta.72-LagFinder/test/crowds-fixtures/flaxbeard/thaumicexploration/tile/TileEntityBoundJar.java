package flaxbeard.thaumicexploration.tile;

import flaxbeard.thaumicexploration.data.BoundJarNetworkManager;

import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.tiles.TileJarFillable;

public class TileEntityBoundJar extends TileJarFillable {
    public int accessTicks = 0;
    public int colour;
    public AspectList aspectList = new AspectList();
    public String networkName = "a";

    public int getSealColor() {
        return this.colour;
    }

    @Override
    public void func_145845_h() {
        this.aspectList = BoundJarNetworkManager.getAspect(this.networkName).copy();
        if (!this.field_145850_b.field_72995_K) {
            if (this.accessTicks > 0) {
                --this.accessTicks;
                this.field_145850_b.func_147471_g(this.field_145851_c, this.field_145848_d, this.field_145849_e);
            }
            if (this.aspect != this.aspectList.getAspects()[0]) {
                this.accessTicks = 80;
                this.aspect = this.aspectList.getAspects()[0];
                this.field_145850_b.func_147471_g(this.field_145851_c, this.field_145848_d, this.field_145849_e);
            }
            if (this.amount != this.aspectList.getAmount(this.aspect)) {
                this.accessTicks = 80;
                this.amount = this.aspectList.getAmount(this.aspect);
                this.field_145850_b.func_147471_g(this.field_145851_c, this.field_145848_d, this.field_145849_e);
            }
            this.field_145850_b.func_147471_g(this.field_145851_c, this.field_145848_d, this.field_145849_e);
        }
        super.func_145845_h();
    }
}
