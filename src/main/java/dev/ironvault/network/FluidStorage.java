package dev.ironvault.network;

import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * A single source of fluids inside a network (a fluid disk, a tank behind a Storage Bus, ...).
 * Amounts are in millibuckets.
 */
public interface FluidStorage extends ResourceStorage<FluidResource> {
}
