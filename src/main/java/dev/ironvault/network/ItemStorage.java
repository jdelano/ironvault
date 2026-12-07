package dev.ironvault.network;

import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * A single source of items inside a network (a storage disk, a linked chest, ...).
 */
public interface ItemStorage extends ResourceStorage<ItemResource> {
}
