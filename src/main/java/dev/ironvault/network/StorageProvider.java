package dev.ironvault.network;

import java.util.function.Consumer;

/**
 * Implemented by network block entities that contribute storage to the network.
 */
public interface StorageProvider {
    void provideStorages(Consumer<ItemStorage> consumer);
}
