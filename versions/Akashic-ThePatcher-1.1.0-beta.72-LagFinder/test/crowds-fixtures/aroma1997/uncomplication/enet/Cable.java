package aroma1997.uncomplication.enet;

import net.minecraft.tileentity.TileEntity;

public class Cable extends TileEntity implements IEnergyConductor {
    public double insulation;
    public boolean gone;

    public Cable(int x, double insulation) {
        field_145851_c = x;
        this.insulation = insulation;
    }

    @Override
    public double getInsulationEnergyAbsorption() {
        return insulation;
    }

    @Override
    public double getInsulationBreakdownEnergy() {
        return insulation + 30;
    }

    @Override
    public double getConductorBreakdownEnergy() {
        return 90;
    }

    @Override
    public void removeInsulation() {
        insulation = Math.max(0, insulation - 10);
    }

    @Override
    public void removeConductor() {
        gone = true;
    }
}
