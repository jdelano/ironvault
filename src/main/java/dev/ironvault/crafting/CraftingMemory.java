package dev.ironvault.crafting;

import dev.ironvault.storage.ResourceInventory;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * An Autocrafter's crafting memory: where a running job keeps the intermediate items it has crafted
 * until a later step uses them. It is the Autocrafter's built-in memory plus the disks in its memory
 * slots, filled in that order (and emptied disks first), so disks stay empty, and removable, as long as
 * the built-in part is enough. Nothing but the job puts items in.
 */
public final class CraftingMemory {
    /** One place items can go: the built-in memory or a disk. */
    public record Part(ResourceInventory<ItemResource> inventory, long capacity, int maxTypes) {
    }

    /** No memory at all: every intermediate stays with the job. */
    public static final CraftingMemory NONE = new CraftingMemory(List.of());

    private final List<Part> parts;

    public CraftingMemory(List<Part> parts) {
        this.parts = parts;
    }

    public long capacity() {
        long n = 0;
        for (Part p : parts) n += p.capacity();
        return n;
    }

    public int maxTypes() {
        int n = 0;
        for (Part p : parts) n += p.maxTypes();
        return n;
    }

    public long used() {
        long n = 0;
        for (Part p : parts) n += p.inventory().total();
        return n;
    }

    public int types() {
        Set<ItemResource> seen = new HashSet<>();
        for (Part p : parts) seen.addAll(p.inventory().contents().keySet());
        return seen.size();
    }

    public boolean isEmpty() {
        for (Part p : parts) if (p.inventory().total() > 0) return false;
        return true;
    }

    public long amount(ItemResource resource) {
        long n = 0;
        for (Part p : parts) n += p.inventory().contents().getOrDefault(resource, 0L);
        return n;
    }

    /** Everything held, merged across parts. */
    public Map<ItemResource, Long> contents() {
        Map<ItemResource, Long> map = new LinkedHashMap<>();
        for (Part p : parts) p.inventory().contents().forEach((r, a) -> map.merge(r, a, Long::sum));
        return map;
    }

    /** Stores what fits, topping up parts that already hold the item first. Returns how many went in. */
    public long insert(ItemResource resource, long amount, boolean simulate) {
        long left = amount;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (Part p : parts) {
                if (left <= 0) break;
                boolean holds = p.inventory().contents().containsKey(resource);
                if (holds != (pass == 0)) continue;
                left -= p.inventory().insert(resource, left, p.capacity(), p.maxTypes(), simulate);
            }
        }
        return amount - left;
    }

    /** Takes up to {@code amount}, from the last disk back to the built-in memory. Returns how many came out. */
    public long extract(ItemResource resource, long amount, boolean simulate) {
        long left = amount;
        for (int i = parts.size() - 1; i >= 0 && left > 0; i--) {
            left -= parts.get(i).inventory().extract(resource, left, simulate);
        }
        return amount - left;
    }
}
