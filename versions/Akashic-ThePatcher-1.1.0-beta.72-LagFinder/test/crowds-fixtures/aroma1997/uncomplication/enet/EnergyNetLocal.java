package aroma1997.uncomplication.enet;

import com.denfop.Config;
import com.denfop.tiles.base.TileEntityCable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;

public class EnergyNetLocal {
    public static class EnergyPath {
        public final List<IEnergyConductor> conductors = new ArrayList<>();
        public int minX, minY, minZ, maxX, maxY, maxZ;
        public double minInsulationEnergyAbsorption, minInsulationBreakdownEnergy, minConductorBreakdownEnergy;
        public long totalEnergyConducted, maxSendedEnergy;
    }

    private final World world;
    private final Map<EntityLivingBase, Double> entityLivingToShockEnergyMap = new HashMap<>();
    public final Map<EnergyPath, Double> paths = new LinkedHashMap<>();
    public final StringBuilder hurt = new StringBuilder();

    public EnergyNetLocal(World world) {
        this.world = world;
    }

    public int noted() {
        return entityLivingToShockEnergyMap.size();
    }

    public double emitEnergyFrom(ChunkCoordinates coords, Object energySource, double amount) {
        List<EnergyPath> activeEnergyPaths = new Vector<>();
        double totalInvLoss = 0.0;
        double source = 1.0;
        Map<EnergyPath, Double> suppliedEnergyPaths = this.paths;
        for (Map.Entry<EnergyPath, Double> entry : suppliedEnergyPaths.entrySet()) {
            EnergyPath energyPath3 = entry.getKey();
            double energyInjected2 = entry.getValue();
            EnergyPath energyPath4 = energyPath3;
            energyPath4.totalEnergyConducted += (long) energyInjected2;
            EnergyPath energyPath5 = energyPath3;
            energyPath5.maxSendedEnergy = (long) Math.max((double) energyPath5.maxSendedEnergy, energyInjected2);
            if (energyInjected2 > energyPath3.minInsulationEnergyAbsorption) {
                List<EntityLivingBase> near = this.world.func_72872_a(EntityLivingBase.class, AxisAlignedBB.func_72330_a(
                    energyPath3.minX - 1, energyPath3.minY - 1, energyPath3.minZ - 1, energyPath3.maxX + 2, energyPath3.maxY + 2, energyPath3.maxZ + 2));
                for (EntityLivingBase entityLiving : near) {
                    double maxShockEnergy = 0.0;
                    for (IEnergyConductor energyConductor : energyPath3.conductors) {
                        TileEntity te = (TileEntity) energyConductor;
                        if (entityLiving.field_70121_D.func_72326_a(AxisAlignedBB.func_72330_a(te.field_145851_c - 1, te.field_145848_d - 1,
                            te.field_145849_e - 1, te.field_145851_c + 2, te.field_145848_d + 2, te.field_145849_e + 2))) {
                            if (te instanceof TileEntityCable) continue;
                            double shockEnergy = energyInjected2 - energyConductor.getInsulationEnergyAbsorption();
                            if (shockEnergy > maxShockEnergy) maxShockEnergy = shockEnergy;
                            if (energyConductor.getInsulationEnergyAbsorption() == energyPath3.minInsulationEnergyAbsorption) break;
                        }
                    }
                    if (this.entityLivingToShockEnergyMap.containsKey(entityLiving)) {
                        this.entityLivingToShockEnergyMap.put(entityLiving, this.entityLivingToShockEnergyMap.get(entityLiving) + maxShockEnergy);
                    } else {
                        this.entityLivingToShockEnergyMap.put(entityLiving, maxShockEnergy);
                    }
                }
                if (energyInjected2 >= energyPath3.minInsulationBreakdownEnergy) {
                    for (IEnergyConductor energyConductor2 : energyPath3.conductors) {
                        if (energyInjected2 >= energyConductor2.getInsulationBreakdownEnergy()) {
                            energyConductor2.removeInsulation();
                            if (energyConductor2.getInsulationEnergyAbsorption() < energyPath3.minInsulationEnergyAbsorption) {
                                energyPath3.minInsulationEnergyAbsorption = (int) energyConductor2.getInsulationEnergyAbsorption();
                            }
                        }
                    }
                }
            }
            if (energyInjected2 >= energyPath3.minConductorBreakdownEnergy) {
                for (IEnergyConductor energyConductor3 : energyPath3.conductors) {
                    if (energyInjected2 >= energyConductor3.getConductorBreakdownEnergy() && !Config.enableIC2EasyMode) {
                        energyConductor3.removeConductor();
                    }
                }
            }
        }
        return amount;
    }

    public void onTickStart() {
        if (!Config.damagecable) return;
        for (Map.Entry<EntityLivingBase, Double> entry : this.entityLivingToShockEnergyMap.entrySet()) {
            hurt.append(entry.getKey().id).append('=').append(entry.getValue()).append(' ');
        }
        this.entityLivingToShockEnergyMap.clear();
    }
}
