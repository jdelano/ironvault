package dev.ironvault.crafting;

import dev.ironvault.storage.ResourceInventory;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * An Autocrafter's crafting memory: where a running job keeps the intermediate items and fluids it has
 * crafted until a later step uses them. It is the Autocrafter's built-in memory (one part for items, one
 * for fluids) plus the disks in its memory slots: item disks hold items and fluid disks hold fluids. Parts
 * fill in order (and empty from the last), so disks stay empty, and removable, as long as the built-in part
 * is enough. Nothing but the job puts anything in.
 */
public final class CraftingMemory {
    /**
     * One place things can go: a built-in part or a disk. {@code kind} is {@link Resources#kind}: 0 holds items, 1 fluids
     * and 2 Mekanism chemicals (both in millibuckets, counted together as the memory's fluid side).
     */
    public record Part(ResourceInventory<? extends Resource> inventory, long capacity, int maxTypes, int kind) {
        public boolean fluid() {
            return kind != 0;
        }

        @SuppressWarnings("unchecked")
        ResourceInventory<Resource> store() {
            return (ResourceInventory<Resource>) inventory;
        }
    }

    /** No memory at all: every intermediate stays with the job. */
    public static final CraftingMemory NONE = new CraftingMemory(List.of());

    private final List<Part> parts;

    public CraftingMemory(List<Part> parts) {
        this.parts = parts;
    }

    private long sum(boolean fluid, java.util.function.ToLongFunction<Part> f) {
        long n = 0;
        for (Part p : parts) if (p.fluid() == fluid) n += f.applyAsLong(p);
        return n;
    }

    private int kinds(boolean fluid) {
        Set<Resource> seen = new HashSet<>();
        for (Part p : parts) if (p.fluid() == fluid) seen.addAll(p.inventory().contents().keySet());
        return seen.size();
    }

    /** Items it can hold. */
    public long capacity() {
        return sum(false, Part::capacity);
    }

    public int maxTypes() {
        return (int) sum(false, Part::maxTypes);
    }

    public long used() {
        return sum(false, p -> p.inventory().total());
    }

    public int types() {
        return kinds(false);
    }

    /** Fluid it can hold, in millibuckets. */
    public long fluidCapacity() {
        return sum(true, Part::capacity);
    }

    public int fluidMaxTypes() {
        return (int) sum(true, Part::maxTypes);
    }

    public long fluidUsed() {
        return sum(true, p -> p.inventory().total());
    }

    public int fluidTypes() {
        return kinds(true);
    }

    public boolean isEmpty() {
        for (Part p : parts) if (p.inventory().total() > 0) return false;
        return true;
    }

    public long amount(Resource resource) {
        long n = 0;
        for (Part p : parts) n += p.inventory().contents().getOrDefault(resource, 0L);
        return n;
    }

    /** Everything held, merged across parts. */
    public Map<Resource, Long> contents() {
        Map<Resource, Long> map = new LinkedHashMap<>();
        for (Part p : parts) p.inventory().contents().forEach((r, a) -> map.merge(r, a, Long::sum));
        return map;
    }

    /** Stores what fits, topping up parts that already hold it first. Returns how much went in. */
    public long insert(Resource resource, long amount, boolean simulate) {
        int kind = Resources.kind(resource);
        long left = amount;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (Part p : parts) {
                if (left <= 0) break;
                if (p.kind() != kind) continue;
                boolean holds = p.inventory().contents().containsKey(resource);
                if (holds != (pass == 0)) continue;
                left -= p.store().insert(resource, left, p.capacity(), p.maxTypes(), simulate);
            }
        }
        return amount - left;
    }

    /** Takes up to {@code amount}, from the last disk back to the built-in memory. Returns how much came out. */
    public long extract(Resource resource, long amount, boolean simulate) {
        int kind = Resources.kind(resource);
        long left = amount;
        for (int i = parts.size() - 1; i >= 0 && left > 0; i--) {
            Part p = parts.get(i);
            if (p.kind() == kind) left -= p.store().extract(resource, left, simulate);
        }
        return amount - left;
    }
}
