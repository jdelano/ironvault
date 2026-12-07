package dev.ironvault.network;

import dev.ironvault.Config;
import dev.ironvault.power.PowerCellBlockEntity;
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

    private static final int RESTART_BUFFER_TICKS = 20;

    private long lastPowerTick = Long.MIN_VALUE;
    private boolean powered;
    private int upkeep;
    private long storedEnergy;
    private long energyCapacity;

    StorageNetwork(ServerLevel level, Set<BlockPos> members) {
        this.level = level;
        this.members = members;
    }

    // ------------------------------------------------------------------ power

    /**
     * Charges this tick's upkeep to the network's Power Cells (at most once per game tick, however
     * many times it is called). With too little stored energy the network goes offline.
     */
    public void updatePower() {
        long now = level.getGameTime();
        if (now == lastPowerTick) return;
        lastPowerTick = now;
        int cost = 0;
        long stored = 0;
        long capacity = 0;
        List<PowerCellBlockEntity> cells = new ArrayList<>();
        for (BlockPos pos : members) {
            if (!level.isLoaded(pos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PowerConsumer consumer) cost += consumer.energyUpkeep();
            if (be instanceof PowerCellBlockEntity cell) {
                cells.add(cell);
                stored += cell.getEnergy();
                capacity += PowerCellBlockEntity.CAPACITY;
            }
        }
        upkeep = cost;
        energyCapacity = capacity;
        if (!Config.requirePower() || cost == 0) {
            // Networks whose devices cost nothing (e.g. a lone Vault Chest) run without a Power Cell.
            powered = true;
        } else if (cells.isEmpty() || stored < cost || (!powered && stored < (long) cost * RESTART_BUFFER_TICKS)) {
            // Once offline, wait for a second's worth of upkeep before restarting, so a network that
            // uses slightly more than it makes does not flicker on and off every tick.
            powered = false;
        } else {
            int remaining = cost;
            for (PowerCellBlockEntity cell : cells) {
                if (remaining <= 0) break;
                remaining -= cell.drain(remaining);
            }
            stored -= cost;
            powered = true;
        }
        storedEnergy = stored;
    }

    /** Whether the network has the energy to run. Always true when power is disabled in the config. */
    public boolean isPowered() {
        updatePower();
        return powered;
    }

    /** Total FE per tick drawn by the devices on this network. */
    public int upkeep() {
        updatePower();
        return upkeep;
    }

    public long storedEnergy() {
        updatePower();
        return storedEnergy;
    }

    public long energyCapacity() {
        updatePower();
        return energyCapacity;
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

    /** All storages in the network, highest priority first. Empty while the network is unpowered. */
    public List<ItemStorage> storages() {
        List<ItemStorage> list = new ArrayList<>();
        if (!isPowered()) return list;
        for (BlockPos pos : members) {
            if (!level.isLoaded(pos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof StorageProvider provider) {
                provider.provideStorages(list::add);
            }
        }
        // A disk copied in creative shares its id with the original; count each disk's contents once.
        java.util.Set<Object> seen = new java.util.HashSet<>();
        list.removeIf(s -> s instanceof dev.ironvault.storage.DiskStorage disk && !seen.add(disk.inventory()));
        list.sort(Comparator.comparingInt(ItemStorage::priority).reversed());
        return list;
    }

    // ------------------------------------------------------------- autocrafting

    public List<dev.ironvault.crafting.AutocrafterBlockEntity> autocrafters() {
        List<dev.ironvault.crafting.AutocrafterBlockEntity> list = new ArrayList<>();
        for (BlockPos pos : members) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof dev.ironvault.crafting.AutocrafterBlockEntity a) list.add(a);
        }
        return list;
    }

    /** Every pattern on the network, by the item it makes. Empty while unpowered. */
    public Map<ItemResource, List<dev.ironvault.crafting.PatternData>> patterns() {
        Map<ItemResource, List<dev.ironvault.crafting.PatternData>> map = new HashMap<>();
        if (!isPowered()) return map;
        for (dev.ironvault.crafting.AutocrafterBlockEntity a : autocrafters()) {
            for (dev.ironvault.crafting.PatternData p : a.patternList()) {
                map.computeIfAbsent(p.outputResource(), k -> new ArrayList<>()).add(p);
            }
        }
        return map;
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
