package dev.ironvault.network;

import java.util.function.Consumer;

/**
 * Implemented by network block entities (and cable bus parts) that contribute storage to the network.
 */
public interface StorageProvider {
    void provideStorages(Consumer<ItemStorage> consumer);

    default void provideFluidStorages(Consumer<FluidStorage> consumer) {
    }

    /**
     * Whether this makes the network a storage network (a Disk Drive, a Vault Chest, a Chest Link or a Storage Bus),
     * whether or not it holds anything right now. Autocrafters on a network with none work on their own.
     */
    default boolean isStorageDevice() {
        return true;
    }
}
