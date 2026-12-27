package aroma1997.uncomplication.enet;

public interface IEnergyConductor {
    double getInsulationEnergyAbsorption();

    double getInsulationBreakdownEnergy();

    double getConductorBreakdownEnergy();

    void removeInsulation();

    void removeConductor();
}
