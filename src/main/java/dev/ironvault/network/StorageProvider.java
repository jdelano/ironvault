package dev.ironvault.network;

import java.util.function.Consumer;

/**
 * Implemented by network block entities (and cable bus parts) that contribute storage to the network. The network keeps
 * what they offer: when the set of storages or their order changes (a disk in or out, a priority or filter), call
 * {@link StorageNetwork#storagesChanged(net.minecraft.world.level.Level, net.minecraft.core.BlockPos)}. Changes to what
 * a storage holds need nothing.
 */
public interface StorageProvider {
    void provideStorages(Consumer<ItemStorage> consumer);

    default void provideFluidStorages(Consumer<FluidStorage> consumer) {
    }

    /** Mekanism chemical storage (chemical disks, chemical tanks behind a Storage Bus). */
    default void provideChemicalStorages(Consumer<ChemicalStorage> consumer) {
    }
}
