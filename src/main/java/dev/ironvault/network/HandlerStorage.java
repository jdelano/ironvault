package dev.ironvault.network;

import java.util.Map;
import java.util.function.Supplier;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * Exposes any block's item handler (chests, barrels, modded inventories...) as network storage.
 */
public class HandlerStorage implements ItemStorage {
    private final Supplier<@Nullable ResourceHandler<ItemResource>> handler;
    private final int priority;

    public HandlerStorage(Supplier<@Nullable ResourceHandler<ItemResource>> handler, int priority) {
        this.handler = handler;
        this.priority = priority;
    }

    @Override
    public void collect(Map<ItemResource, Long> out) {
        ResourceHandler<ItemResource> h = handler.get();
        if (h == null) return;
        for (int i = 0; i < h.size(); i++) {
            ItemResource res = h.getResource(i);
            if (res.isEmpty()) continue;
            long amount = h.getAmountAsLong(i);
            if (amount > 0) out.merge(res, amount, Long::sum);
        }
    }

    @Override
    public long insert(ItemResource resource, long amount, boolean simulate) {
        ResourceHandler<ItemResource> h = handler.get();
        if (h == null || resource.isEmpty() || amount <= 0) return 0;
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = h.insert(resource, (int) Math.min(Integer.MAX_VALUE, amount), tx);
            if (!simulate) tx.commit();
            return inserted;
        }
    }

    @Override
    public long extract(ItemResource resource, long amount, boolean simulate) {
        ResourceHandler<ItemResource> h = handler.get();
        if (h == null || resource.isEmpty() || amount <= 0) return 0;
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = h.extract(resource, (int) Math.min(Integer.MAX_VALUE, amount), tx);
            if (!simulate) tx.commit();
            return extracted;
        }
    }

    @Override
    public boolean contains(ItemResource resource) {
        ResourceHandler<ItemResource> h = handler.get();
        if (h == null) return false;
        for (int i = 0; i < h.size(); i++) {
            if (resource.equals(h.getResource(i)) && h.getAmountAsLong(i) > 0) return true;
        }
        return false;
    }

    @Override
    public int priority() {
        return priority;
    }
}
