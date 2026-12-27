package dev.ironvault.workbench;

import dev.ironvault.compat.ForeignCells;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.storage.DiskFilter;
import dev.ironvault.storage.DiskSavedData;
import dev.ironvault.storage.DiskStorage;
import dev.ironvault.storage.FluidDiskSavedData;
import dev.ironvault.storage.FluidDiskStorage;
import dev.ironvault.storage.MountedCell;
import dev.ironvault.storage.ResourceInventory;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A disk or another mod's storage cell on a Disk Workbench, seen as storage: an Iron Vault disk's contents, or an AE2
 * cell mounted through AE2's cell API. {@link #finish()} writes the changes back onto the item.
 */
final class DiskMedia {
    final @Nullable ItemStorage items;
    final @Nullable FluidStorage fluids;
    final dev.ironvault.network.@Nullable ChemicalStorage chemicals;
    /** Two views with the same identity are the same disk (a creative copy shares its contents with the original). */
    final Object identity;
    private final Runnable finish;

    private DiskMedia(@Nullable ItemStorage items, @Nullable FluidStorage fluids, Object identity, Runnable finish) {
        this(items, fluids, null, identity, finish);
    }

    private DiskMedia(@Nullable ItemStorage items, @Nullable FluidStorage fluids, dev.ironvault.network.@Nullable ChemicalStorage chemicals,
                      Object identity, Runnable finish) {
        this.chemicals = chemicals;
        this.items = items;
        this.fluids = fluids;
        this.identity = identity;
        this.finish = finish;
    }

    /**
     * The storage of a disk or cell, or null if the stack is neither. With {@code filtered}, an Iron Vault disk only takes
     * what its own filter lets in (an AE2 cell always applies its partition itself).
     */
    static @Nullable DiskMedia of(ItemStack stack, MinecraftServer server, boolean filtered) {
        if (stack.getItem() instanceof StorageDiskItem disk) {
            UUID id = ensureId(stack);
            DiskFilter filter = filtered ? DiskFilter.of(stack) : DiskFilter.NONE;
            if (disk.kind() == dev.ironvault.storage.DiskKind.CHEMICAL) {
                var inv = dev.ironvault.storage.ChemicalDiskSavedData.get(server).getOrCreate(id);
                var storage = new dev.ironvault.storage.ChemicalDiskStorage(inv, disk.tier(), () -> {});
                storage.withDiskFilter(filter);
                return new DiskMedia(null, null, storage, inv, () -> refreshUsage(stack, inv));
            }
            if (disk.isFluid()) {
                var inv = FluidDiskSavedData.get(server).getOrCreate(id);
                FluidDiskStorage storage = new FluidDiskStorage(inv, disk.tier(), () -> {});
                storage.withDiskFilter(filter);
                return new DiskMedia(null, storage, inv, () -> refreshUsage(stack, inv));
            }
            var inv = DiskSavedData.get(server).getOrCreate(id);
            DiskStorage storage = new DiskStorage(inv, disk.tier(), () -> {});
            storage.withDiskFilter(filter);
            return new DiskMedia(storage, null, inv, () -> refreshUsage(stack, inv));
        }
        MountedCell cell = ForeignCells.mount(stack, () -> {});
        if (cell == null) return null;
        List<ItemStorage> items = new ArrayList<>(1);
        List<FluidStorage> fluids = new ArrayList<>(1);
        cell.provide(items::add, fluids::add, r -> true, r -> true, 0);
        return new DiskMedia(items.isEmpty() ? null : items.getFirst(), fluids.isEmpty() ? null : fluids.getFirst(), stack, cell::flush);
    }

    void finish() {
        finish.run();
    }

    static UUID ensureId(ItemStack stack) {
        UUID id = stack.get(ModComponents.DISK_ID.get());
        if (id == null) {
            id = UUID.randomUUID();
            stack.set(ModComponents.DISK_ID.get(), id);
        }
        return id;
    }

    /** Keeps the "Items: n / max" line on a disk's tooltip in step with its contents. */
    static void refreshUsage(ItemStack stack, ResourceInventory<?> inv) {
        ModComponents.DiskUsage usage = new ModComponents.DiskUsage(inv.total(), inv.types());
        if (!usage.equals(stack.get(ModComponents.DISK_USAGE.get()))) stack.set(ModComponents.DISK_USAGE.get(), usage);
    }
}
