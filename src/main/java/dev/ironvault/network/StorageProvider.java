package dev.ironvault.network;

import java.util.function.Consumer;

/**
 * Implemented by network block entities (and cable bus parts) that contribute storage to the network.
 */
public interface StorageProvider {
    void provideStorages(Consumer<ItemStorage> consumer);

    default void provideFluidStorages(Consumer<FluidStorage> consumer) {
    }
}
