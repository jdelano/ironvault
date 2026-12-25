package dev.ironvault.power;

/** A device that can power the machines it's attached to from its network's FE disks (with an FE Card). */
public interface EnergySupplier {
    EnergySupply energySupply();
}
