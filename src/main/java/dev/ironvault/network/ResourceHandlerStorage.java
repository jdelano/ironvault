package dev.ironvault.network;

import java.util.Map;
import java.util.function.Supplier;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/** Exposes a block's resource handler (a chest, a tank, a modded inventory...) as network storage. */
public abstract class ResourceHandlerStorage<R extends Resource> implements ResourceStorage<R> {
    private final Supplier<@Nullable ResourceHandler<R>> handler;
    private final int priority;

    protected ResourceHandlerStorage(Supplier<@Nullable ResourceHandler<R>> handler, int priority) {
        this.handler = handler;
        this.priority = priority;
    }

    @Override
    public void collect(Map<R, Long> out) {
        ResourceHandler<R> h = handler.get();
        if (h == null) return;
        for (int i = 0; i < h.size(); i++) {
            R res = h.getResource(i);
            if (res.isEmpty()) continue;
            long amount = h.getAmountAsLong(i);
            if (amount > 0) out.merge(res, amount, Long::sum);
        }
    }

    @Override
    public long insert(R resource, long amount, boolean simulate) {
        ResourceHandler<R> h = handler.get();
        if (h == null || resource.isEmpty() || amount <= 0) return 0;
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = h.insert(resource, (int) Math.min(Integer.MAX_VALUE, amount), tx);
            if (!simulate) tx.commit();
            return inserted;
        }
    }

    @Override
    public long extract(R resource, long amount, boolean simulate) {
        ResourceHandler<R> h = handler.get();
        if (h == null || resource.isEmpty() || amount <= 0) return 0;
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = h.extract(resource, (int) Math.min(Integer.MAX_VALUE, amount), tx);
            if (!simulate) tx.commit();
            return extracted;
        }
    }

    @Override
    public boolean contains(R resource) {
        ResourceHandler<R> h = handler.get();
        if (h == null) return false;
        for (int i = 0; i < h.size(); i++) {
            if (resource.equals(h.getResource(i)) && h.getAmountAsLong(i) > 0) return true;
        }
        return false;
    }

    @Override
    public long amount(R resource) {
        ResourceHandler<R> h = handler.get();
        if (h == null) return 0;
        long total = 0;
        for (int i = 0; i < h.size(); i++) {
            if (resource.equals(h.getResource(i))) total += Math.max(0, h.getAmountAsLong(i));
        }
        return total;
    }

    @Override
    public int priority() {
        return priority;
    }
}
