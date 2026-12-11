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

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    public Map<R, Long> contents() {
        return contents;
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
    }

    public long insert(R resource, long amount, long capacity, int maxTypes, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        boolean known = contents.containsKey(resource);
        if (!known && contents.size() >= maxTypes) return 0;
        long accepted = Math.min(amount, capacity - total);
        if (accepted <= 0) return 0;
        if (!simulate) {
            contents.merge(resource, accepted, Long::sum);
            total += accepted;
            onChange.run();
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
        }
        return taken;
    }
}
