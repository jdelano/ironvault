package dev.ironvault.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.CellState;
import appeng.api.storage.cells.IBasicCellItem;
import appeng.api.storage.cells.ICellWorkbenchItem;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import dev.ironvault.compat.ForeignCells;
import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.ResourceStorage;
import dev.ironvault.storage.MountedCell;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * Applied Energistics 2 storage cells in a Disk Drive, through AE2's cell API: its own item and fluid cells, and any
 * other mod's cells registered with it. Only loaded when AE2 is installed (see {@link ForeignCells}).
 */
public final class Ae2Cells {
    /**
     * The most of one thing a cell reports. Infinite cells report up to Long.MAX_VALUE, which would overflow when the
     * network adds up what all its storage holds; this is still more than a network could ever use.
     */
    static final long MAX_REPORTED = 1L << 50;
    /** AE2 counts 8 items to a byte (a bucket of fluid takes as much room as 8 items, as on our fluid disks: 1). */
    private static final long ITEMS_PER_BYTE = 8;

    private Ae2Cells() {
    }

    public static boolean isCell(ItemStack stack) {
        return StorageCells.isCellHandled(stack);
    }

    public static @Nullable MountedCell mount(ItemStack stack, Runnable onChange) {
        Mounted mounted = new Mounted(stack, onChange);
        return mounted.cell == null ? null : mounted;
    }

    // ------------------------------------------------------------------ partition (a Disk Workbench edits it)

    /** Whether the cell has a partition list that can be edited (AE2's own cells do). */
    public static boolean canPartition(ItemStack stack) {
        return stack.getItem() instanceof ICellWorkbenchItem item && item.isEditable(stack);
    }

    /** The cell's partition list, slot by slot, as ghost stacks: items as themselves, fluids as fluid markers. */
    public static List<ItemStack> partition(ItemStack stack) {
        if (!canPartition(stack)) return List.of();
        appeng.util.ConfigInventory config = ((ICellWorkbenchItem) stack.getItem()).getConfigInventory(stack);
        List<ItemStack> out = new ArrayList<>(config.size());
        for (int i = 0; i < config.size(); i++) out.add(ghost(config.getKey(i)));
        return out;
    }

    /** Lists a ghost stack (or nothing) in one slot of the cell's partition; a bucket on a fluid cell lists its fluid. */
    public static void setPartition(ItemStack stack, int slot, ItemStack ghost) {
        if (!canPartition(stack)) return;
        appeng.util.ConfigInventory config = ((ICellWorkbenchItem) stack.getItem()).getConfigInventory(stack);
        if (slot < 0 || slot >= config.size()) return;
        AEKey key = ghost.isEmpty() ? null : key(ghost, stack);
        config.setStack(slot, key == null ? null : new GenericStack(key, 0));
    }

    private static ItemStack ghost(@Nullable AEKey key) {
        if (key instanceof AEItemKey item) return item.toStack(1);
        if (key instanceof AEFluidKey fluid) return dev.ironvault.crafting.GhostFluid.stack(fluid.toResource(), 1000);
        return ItemStack.EMPTY;
    }

    private static @Nullable AEKey key(ItemStack ghost, ItemStack cell) {
        if (dev.ironvault.crafting.GhostFluid.isFluid(ghost)) {
            FluidResource fluid = dev.ironvault.crafting.GhostFluid.resource(ghost);
            return fluid.isEmpty() ? null : AEFluidKey.of(fluid);
        }
        if (cell.getItem() instanceof IBasicCellItem basic && basic.getKeyType() == AEKeyType.fluids()) {
            FluidResource fluid = dev.ironvault.storage.Fluids.contained(ghost);
            return fluid.isEmpty() ? null : AEFluidKey.of(fluid);
        }
        return AEItemKey.of(ItemResource.of(ghost));
    }

    /** How full a cell is, its size in items (0 if it has none we can tell) and its tooltip lines. */
    public static ForeignCells.Info info(ItemStack stack) {
        StorageCell cell = StorageCells.getCellInventory(stack, null);
        if (cell == null) return ForeignCells.Info.NONE;
        List<Component> lines = new ArrayList<>();
        lines.add(stack.getHoverName());
        double fill = fill(cell);
        long capacity = 0;
        long used = 0;
        Sizes sizes = sizes(cell);
        if (sizes != null) {
            capacity = sizes.totalBytes * ITEMS_PER_BYTE;
            used = Math.round(fill * capacity);
            lines.add(Component.translatable("gui.ironvault.ae2.bytes", String.format("%,d", sizes.usedBytes), String.format("%,d", sizes.totalBytes))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.ironvault.ae2.types", sizes.storedTypes, sizes.totalTypes).withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("gui.ironvault.ae2.state." + cell.getStatus().name().toLowerCase(java.util.Locale.ROOT))
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("gui.ironvault.ae2.cell").withStyle(ChatFormatting.DARK_GRAY));
        return new ForeignCells.Info(fill, capacity, used, List.copyOf(lines));
    }

    private record Sizes(long usedBytes, long totalBytes, long storedTypes, long totalTypes) {
    }

    /** Byte and type counts, for AE2's own cells (other cells only say whether they're empty or full). */
    private static @Nullable Sizes sizes(StorageCell cell) {
        try {
            if (cell instanceof appeng.me.cells.BasicCellInventory basic && basic.getTotalBytes() > 0) {
                return new Sizes(basic.getUsedBytes(), basic.getTotalBytes(), basic.getStoredItemTypes(), basic.getTotalItemTypes());
            }
        } catch (LinkageError e) {
            // A version of AE2 without these: fall back to the cell's state
        }
        return null;
    }

    static double fill(StorageCell cell) {
        Sizes sizes = sizes(cell);
        if (sizes != null) {
            double bytes = (double) sizes.usedBytes / sizes.totalBytes;
            double types = sizes.totalTypes > 0 ? (double) sizes.storedTypes / sizes.totalTypes : 0;
            return Math.min(1, Math.max(bytes, types));
        }
        CellState state = cell.getStatus();
        return switch (state) {
            case FULL -> 1;
            case TYPES_FULL -> 0.9;
            case NOT_EMPTY -> 0.5;
            default -> 0;
        };
    }

    /** One cell in a drive slot. AE2 calls {@link #saveChanges} when its contents change; the drive then flushes it. */
    private static final class Mounted implements MountedCell, ISaveProvider {
        private final ItemStack stack;
        private final @Nullable StorageCell cell;
        private final Runnable onChange;
        private final boolean items;
        private final boolean fluids;
        private boolean dirty;

        Mounted(ItemStack stack, Runnable onChange) {
            this.stack = stack;
            this.onChange = onChange;
            this.cell = StorageCells.getCellInventory(stack, this);
            // AE2's own cells hold one kind; other cells might hold either
            AEKeyType type = stack.getItem() instanceof IBasicCellItem basic ? basic.getKeyType() : null;
            this.items = type == null || type == AEKeyType.items();
            this.fluids = type == null || type == AEKeyType.fluids();
        }

        @Override
        public ItemStack stack() {
            return stack;
        }

        @Override
        public void saveChanges() {
            dirty = true;
            onChange.run();
        }

        @Override
        public boolean flush() {
            if (!dirty || cell == null) return false;
            dirty = false;
            cell.persist();
            return true;
        }

        @Override
        public double fill() {
            return cell == null ? 0 : Ae2Cells.fill(cell);
        }

        @Override
        public void provide(Consumer<ItemStorage> itemOut, Consumer<FluidStorage> fluidOut, Predicate<ItemResource> acceptsItem,
                Predicate<FluidResource> acceptsFluid, int priority) {
            if (cell == null) return;
            java.util.Set<AEKey> listed = partitioned(stack, cell);
            if (items) itemOut.accept(new Items(cell, acceptsItem, priority, listed));
            if (fluids) fluidOut.accept(new Fluids(cell, acceptsFluid, priority, listed));
        }
    }

    /**
     * What a cell's partition (an allow list) names: in AE2's ME Drive such a cell gets those first, and so it does in a
     * Disk Drive. Empty for a cell without one, or with an Inverter Card making it a block list.
     */
    private static java.util.Set<AEKey> partitioned(ItemStack stack, StorageCell cell) {
        if (!(stack.getItem() instanceof ICellWorkbenchItem item)) return java.util.Set.of();
        try {
            if (cell instanceof appeng.me.cells.BasicCellInventory basic
                    && basic.getPartitionListMode() == appeng.api.config.IncludeExclude.BLACKLIST) return java.util.Set.of();
            return java.util.Set.copyOf(item.getConfigInventory(stack).keySet());
        } catch (LinkageError e) {
            return java.util.Set.of();
        }
    }

    /** The network's view of one kind of resource in a cell. Amounts are items, or millibuckets as in AE2. */
    private abstract static class CellStorage<R extends Resource> implements ResourceStorage<R> {
        private static final IActionSource SOURCE = IActionSource.empty();
        private final StorageCell cell;
        private final Predicate<R> accepts;
        private final int priority;
        private final java.util.Set<AEKey> listed;

        CellStorage(StorageCell cell, Predicate<R> accepts, int priority, java.util.Set<AEKey> listed) {
            this.cell = cell;
            this.accepts = accepts;
            this.priority = priority;
            this.listed = listed;
        }

        abstract @Nullable AEKey key(R resource);

        abstract @Nullable R resource(AEKey key);

        @Override
        public void collect(Map<R, Long> out) {
            for (Object2LongMap.Entry<AEKey> entry : cell.getAvailableStacks()) {
                long amount = entry.getLongValue();
                if (amount <= 0) continue;
                R resource = resource(entry.getKey());
                if (resource != null) out.merge(resource, Math.min(amount, MAX_REPORTED), Long::sum);
            }
        }

        @Override
        public long insert(R resource, long amount, boolean simulate) {
            if (amount <= 0 || !accepts.test(resource)) return 0;
            AEKey key = key(resource);
            return key == null ? 0 : cell.insert(key, amount, simulate ? Actionable.SIMULATE : Actionable.MODULATE, SOURCE);
        }

        @Override
        public long extract(R resource, long amount, boolean simulate) {
            if (amount <= 0) return 0;
            AEKey key = key(resource);
            return key == null ? 0 : cell.extract(key, amount, simulate ? Actionable.SIMULATE : Actionable.MODULATE, SOURCE);
        }

        @Override
        public boolean contains(R resource) {
            AEKey key = key(resource);
            return key != null && cell.extract(key, 1, Actionable.SIMULATE, SOURCE) > 0;
        }

        @Override
        public boolean mayPreferUnheld() {
            return true;
        }

        /** As in AE2's ME Drive: a cell holding some, or partitioned for it, takes it first. */
        @Override
        public boolean prefers(R resource) {
            if (contains(resource)) return true;
            AEKey key = key(resource);
            return key != null && accepts.test(resource) && (listed.contains(key) || cell.isPreferredStorageFor(key, SOURCE));
        }

        @Override
        public int priority() {
            return priority;
        }
    }

    private static final class Items extends CellStorage<ItemResource> implements ItemStorage {
        Items(StorageCell cell, Predicate<ItemResource> accepts, int priority, java.util.Set<AEKey> listed) {
            super(cell, accepts, priority, listed);
        }

        @Override
        @Nullable AEKey key(ItemResource resource) {
            return resource.isEmpty() ? null : AEItemKey.of(resource);
        }

        @Override
        @Nullable ItemResource resource(AEKey key) {
            return key instanceof AEItemKey item ? item.toResource() : null;
        }
    }

    private static final class Fluids extends CellStorage<FluidResource> implements FluidStorage {
        Fluids(StorageCell cell, Predicate<FluidResource> accepts, int priority, java.util.Set<AEKey> listed) {
            super(cell, accepts, priority, listed);
        }

        @Override
        @Nullable AEKey key(FluidResource resource) {
            return resource.isEmpty() ? null : AEFluidKey.of(resource);
        }

        @Override
        @Nullable FluidResource resource(AEKey key) {
            return key instanceof AEFluidKey fluid ? fluid.toResource() : null;
        }
    }
}
