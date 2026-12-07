package dev.ironvault.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** The contents of one storage disk. Lives in {@link DiskSavedData}, keyed by the disk's id. */
public class DiskInventory {
    private record Entry(ItemResource resource, long amount) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemResource.CODEC.fieldOf("resource").forGetter(Entry::resource),
                Codec.LONG.fieldOf("amount").forGetter(Entry::amount)
        ).apply(i, Entry::new));
    }

    public static final Codec<DiskInventory> CODEC = Entry.CODEC.listOf().xmap(DiskInventory::fromEntries, DiskInventory::toEntries);

    private final LinkedHashMap<ItemResource, Long> items = new LinkedHashMap<>();
    private long total;
    private Runnable onChange = () -> {};

    private static DiskInventory fromEntries(List<Entry> entries) {
        DiskInventory inv = new DiskInventory();
        for (Entry e : entries) {
            if (!e.resource().isEmpty() && e.amount() > 0) {
                inv.items.merge(e.resource(), e.amount(), Long::sum);
                inv.total += e.amount();
            }
        }
        return inv;
    }

    private List<Entry> toEntries() {
        List<Entry> list = new ArrayList<>(items.size());
        items.forEach((r, a) -> list.add(new Entry(r, a)));
        return list;
    }

    void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    public Map<ItemResource, Long> items() {
        return items;
    }

    public long total() {
        return total;
    }

    public int types() {
        return items.size();
    }

    public long insert(ItemResource resource, long amount, long capacity, int maxTypes, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        boolean known = items.containsKey(resource);
        if (!known && items.size() >= maxTypes) return 0;
        long accepted = Math.min(amount, capacity - total);
        if (accepted <= 0) return 0;
        if (!simulate) {
            items.merge(resource, accepted, Long::sum);
            total += accepted;
            onChange.run();
        }
        return accepted;
    }

    public long extract(ItemResource resource, long amount, boolean simulate) {
        Long stored = items.get(resource);
        if (stored == null || amount <= 0) return 0;
        long taken = Math.min(stored, amount);
        if (!simulate) {
            if (taken == stored) items.remove(resource);
            else items.put(resource, stored - taken);
            total -= taken;
            onChange.run();
        }
        return taken;
    }
}
