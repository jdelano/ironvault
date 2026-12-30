package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.neoforged.neoforge.transfer.resource.Resource;

/** Amounts of resources on one disk: items ({@link DiskInventory}) or fluids in millibuckets ({@link FluidDiskInventory}). */
public class ResourceInventory<R extends Resource> {
    private record Entry<R>(R resource, long amount) {
    }

    /** Saved as a list of {resource, amount} entries. */
    protected static <R extends Resource, I extends ResourceInventory<R>> Codec<I> codec(Codec<R> resourceCodec, Supplier<I> factory) {
        Codec<Entry<R>> entry = RecordCodecBuilder.create(i -> i.group(
                resourceCodec.fieldOf("resource").forGetter(Entry::resource),
                Codec.LONG.fieldOf("amount").forGetter(Entry::amount)
        ).apply(i, Entry::new));
        return entry.listOf().xmap(list -> {
            I inv = factory.get();
            ResourceInventory<R> base = inv; // private fields are reached through the base type
            for (Entry<R> e : list) {
                if (!e.resource().isEmpty() && e.amount() > 0) {
                    base.contents.merge(e.resource(), e.amount(), Long::sum);
                    base.total += e.amount();
                }
            }
            return inv;
        }, inv -> {
            List<Entry<R>> list = new ArrayList<>(inv.types());
            inv.contents().forEach((r, a) -> list.add(new Entry<>(r, a)));
            return list;
        });
    }

    private final LinkedHashMap<R, Long> contents = new LinkedHashMap<>();
    private long total;
    private Runnable onChange = () -> {};
    /** Networks keeping an index of this disk's contents (usually none or one). */
    private final List<Watcher<R>> watchers = new ArrayList<>(1);

    /** Told of every change to a disk's contents, as it happens. */
    public interface Watcher<R extends Resource> {
        /** {@code resource} went up or down by {@code delta}; the disk now holds {@code now} of it. */
        void changed(ResourceInventory<R> inventory, R resource, long delta, long now);

        /** Everything may have changed (the disk was emptied). */
        void reset(ResourceInventory<R> inventory);
    }

    public void watch(Watcher<R> watcher) {
        watchers.add(watcher);
    }

    public void unwatch(Watcher<R> watcher) {
        watchers.remove(watcher);
    }

    private void changed(R resource, long delta, long now) {
        for (int i = 0; i < watchers.size(); i++) watchers.get(i).changed(this, resource, delta, now);
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    public Map<R, Long> contents() {
        return contents;
    }

    /** How much of a resource it holds (of any kind of resource: 0 for another kind). */
    public long amountOf(Object resource) {
        Long a = contents.get(resource);
        return a == null ? 0 : a;
    }

    public long total() {
        return total;
    }

    public int types() {
        return contents.size();
    }

    /** Empties the inventory. */
    public void clear() {
        if (contents.isEmpty()) return;
        contents.clear();
        total = 0;
        onChange.run();
        for (int i = 0; i < watchers.size(); i++) watchers.get(i).reset(this);
    }

    /** Whether a kind it doesn't hold yet could go in: room for another kind and another unit (no lookups). */
    public boolean roomForNewKind(long capacity, int maxTypes) {
        return contents.size() < maxTypes && total < capacity;
    }

    public long insert(R resource, long amount, long capacity, int maxTypes, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        boolean known = contents.containsKey(resource);
        if (!known && contents.size() >= maxTypes) return 0;
        long accepted = Math.min(amount, capacity - total);
        if (accepted <= 0) return 0;
        if (!simulate) {
            long now = contents.merge(resource, accepted, Long::sum);
            total += accepted;
            onChange.run();
            if (!watchers.isEmpty()) changed(resource, accepted, now);
        }
        return accepted;
    }

    public long extract(R resource, long amount, boolean simulate) {
        Long stored = contents.get(resource);
        if (stored == null || amount <= 0) return 0;
        long taken = Math.min(stored, amount);
        if (!simulate) {
            if (taken == stored) contents.remove(resource);
            else contents.put(resource, stored - taken);
            total -= taken;
            onChange.run();
            if (!watchers.isEmpty()) changed(resource, -taken, stored - taken);
        }
        return taken;
    }
}
