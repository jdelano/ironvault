package dev.ironvault.network;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * One connected group of network blocks. Storage is gathered fresh on every
 * operation, so disks swapped in a drive or chests filled by hand are seen at once.
 */
public class StorageNetwork {
    private final ServerLevel level;
    private final Set<BlockPos> members;
    private boolean valid = true;

    StorageNetwork(ServerLevel level, Set<BlockPos> members) {
        this.level = level;
        this.members = members;
    }

    public ServerLevel level() {
        return level;
    }

    public Set<BlockPos> members() {
        return members;
    }

    public boolean isValid() {
        return valid;
    }

    void invalidate() {
        valid = false;
    }

    /** All storages in the network, highest priority first. */
    public List<ItemStorage> storages() {
        List<ItemStorage> list = new ArrayList<>();
        for (BlockPos pos : members) {
            if (!level.isLoaded(pos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof StorageProvider provider) {
                provider.provideStorages(list::add);
            }
        }
        list.sort(Comparator.comparingInt(ItemStorage::priority).reversed());
        return list;
    }

    /** Totals of every item in the network. */
    public Map<ItemResource, Long> snapshot() {
        Map<ItemResource, Long> out = new HashMap<>();
        for (ItemStorage s : storages()) s.collect(out);
        return out;
    }

    public long count(ItemResource resource) {
        Map<ItemResource, Long> tmp = new HashMap<>();
        for (ItemStorage s : storages()) {
            if (s.contains(resource)) s.collect(tmp);
        }
        return tmp.getOrDefault(resource, 0L);
    }

    /**
     * Inserts items, preferring storages that already hold the same item so like items stay together.
     * @return how many were accepted.
     */
    public long insert(ItemResource resource, long amount, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        List<ItemStorage> storages = storages();
        long remaining = amount;
        for (ItemStorage s : storages) {
            if (remaining <= 0) break;
            if (s.contains(resource)) remaining -= s.insert(resource, remaining, simulate);
        }
        for (ItemStorage s : storages) {
            if (remaining <= 0) break;
            remaining -= s.insert(resource, remaining, simulate);
        }
        return amount - remaining;
    }

    /** @return how many were removed. Lowest-priority storages are drained first. */
    public long extract(ItemResource resource, long amount, boolean simulate) {
        if (resource.isEmpty() || amount <= 0) return 0;
        List<ItemStorage> storages = storages();
        long remaining = amount;
        for (int i = storages.size() - 1; i >= 0 && remaining > 0; i--) {
            remaining -= storages.get(i).extract(resource, remaining, simulate);
        }
        return amount - remaining;
    }

    /** Inserts a stack and returns what did not fit. */
    public ItemStack insertStack(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        long inserted = insert(ItemResource.of(stack), stack.getCount(), false);
        return stack.copyWithCount(stack.getCount() - (int) inserted);
    }

    /** Extracts up to {@code max} items as a stack (capped at the item's max stack size). */
    public ItemStack extractStack(ItemResource resource, int max) {
        int want = Math.min(max, resource.getMaxStackSize());
        long got = extract(resource, want, false);
        return got <= 0 ? ItemStack.EMPTY : resource.toStack((int) got);
    }
}
