package dev.ironvault.network;

/** A network device that costs energy to keep running. */
public interface PowerConsumer {
    /** FE per tick this device draws from the network's Power Cells. */
    int energyUpkeep();
}
