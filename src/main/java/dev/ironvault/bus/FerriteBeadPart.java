package dev.ironvault.bus;

import net.minecraft.core.Direction;

/**
 * A Ferrite Bead on a cable's side: the cable doesn't join the network block on that side, so two networks can run side
 * by side (or a cable can pass a device) without becoming one. Like a real ferrite bead, which stops signals but lets
 * power through, it still shares power: the networks on its two sides pay each other's upkeep from their Power Cells,
 * FE Disks and standalone Autocrafters (see {@link dev.ironvault.network.StorageNetwork#updatePower}).
 */
public class FerriteBeadPart extends Part {
    public FerriteBeadPart(CableBusBlockEntity host, Direction side) {
        super(host, side);
    }

    @Override
    public PartType type() {
        return PartType.FERRITE_BEAD;
    }

    @Override
    public int energyUpkeep() {
        return 0;
    }
}
