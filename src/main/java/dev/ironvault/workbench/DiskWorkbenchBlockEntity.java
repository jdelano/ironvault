package dev.ironvault.workbench;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.compat.ForeignCells;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.network.ResourceStorage;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.storage.DiskFilter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * The Disk Workbench, after AE2's Cell Workbench. Its top slot holds the disk being set up: an Iron Vault disk gets its
 * own filter (a {@link DiskFilter} on the item), an AE2 cell its partition list. The slot beside it holds a second
 * disk or cell that the first one's contents can be moved into, as much as fits there.
 * <p>
 * On a network it also works as an IO Port ({@link IoMode}): it empties the disk in the top slot into the network, or
 * fills it from the network (as its filter allows), then moves it to the second slot. Pipes put disks in the top slot
 * and take finished ones from the second.
 */
public class DiskWorkbenchBlockEntity extends BlockEntity implements MenuProvider, dev.ironvault.network.PowerConsumer {
    /** What it does with the disk in the top slot. */
    public enum IoMode { MOVE, EMPTY, FILL }

    /** Each operation (every {@link #IO_INTERVAL} ticks) moves up to this many items, and buckets of fluid. */
    public static final int IO_ITEMS = 16_384;
    public static final long IO_FLUID = 256_000;
    private static final int IO_INTERVAL = 4;

    /** What the IO Port is doing, for the window. */
    public static final int STATUS_IDLE = 0, STATUS_WORKING = 1, STATUS_NO_NETWORK = 2, STATUS_NO_ROOM = 3, STATUS_DONE_WAITING = 4;

    private IoMode ioMode = IoMode.MOVE;
    private int ioStatus = STATUS_IDLE;
    public static final int DISK = 0;
    public static final int TARGET = 1;

    /** How a move went. */
    public enum Outcome { MOVED, PARTLY, NOTHING_FIT, EMPTY, KINDS_DIFFER, SAME_DISK, NO_DISK }

    /** What a move did: items, and fluids in millibuckets, moved and left behind. */
    public record MoveResult(Outcome outcome, long items, long itemsLeft, long fluid, long fluidLeft) {
        static MoveResult of(Outcome outcome) {
            return new MoveResult(outcome, 0, 0, 0, 0);
        }
    }

    private final SimpleContainer slots = new SimpleContainer(2) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return DiskDriveBlockEntity.isMedia(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            // An id from the start, so the window can tell one disk from another
            if (stack.getItem() instanceof StorageDiskItem && level != null && !level.isClientSide()) DiskMedia.ensureId(stack);
            super.setItem(slot, stack);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            DiskWorkbenchBlockEntity.this.setChanged();
        }
    };

    public DiskWorkbenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISK_WORKBENCH.get(), pos, state);
    }

    public SimpleContainer slots() {
        return slots;
    }

    public IoMode ioMode() {
        return ioMode;
    }

    public int ioStatus() {
        return ioStatus;
    }

    /** Moves on to the next mode: move between disks, empty into the network, fill from the network. */
    public void cycleIoMode() {
        ioMode = IoMode.values()[(ioMode.ordinal() + 1) % IoMode.values().length];
        ioStatus = STATUS_IDLE;
        setChanged();
    }

    public void setIoMode(IoMode mode) {
        ioMode = mode;
        ioStatus = STATUS_IDLE;
        setChanged();
    }

    @Override
    public int energyUpkeep() {
        return ioMode == IoMode.MOVE ? 0 : 2;
    }

    // ------------------------------------------------------------------ IO Port

    public void serverTick() {
        if (ioMode == IoMode.MOVE || !(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % IO_INTERVAL != 0) return;
        ItemStack disk = slots.getItem(DISK);
        if (disk.isEmpty()) {
            ioStatus = STATUS_IDLE;
            return;
        }
        var network = dev.ironvault.network.NetworkManager.get(serverLevel, worldPosition);
        if (network == null || !network.isPowered()) {
            ioStatus = STATUS_NO_NETWORK;
            return;
        }
        DiskMedia media = DiskMedia.of(disk, serverLevel.getServer(), ioMode == IoMode.FILL);
        if (media == null) return;
        long moved = ioMode == IoMode.EMPTY ? emptyInto(network, media) : fillFrom(network, media, dev.ironvault.storage.DiskFilter.of(disk));
        media.finish();
        if (moved > 0) slots.setChanged();
        // Emptied, or nothing more to fill it with: on to the second slot when it's free
        boolean done = ioMode == IoMode.EMPTY ? isEmpty(media) : moved == 0;
        if (!done) {
            ioStatus = moved > 0 ? STATUS_WORKING : STATUS_NO_ROOM;
            return;
        }
        if (slots.getItem(TARGET).isEmpty()) {
            slots.setItem(TARGET, disk);
            slots.setItem(DISK, ItemStack.EMPTY);
            ioStatus = STATUS_IDLE;
        } else {
            ioStatus = STATUS_DONE_WAITING;
        }
    }

    private static boolean isEmpty(DiskMedia media) {
        Map<Resource, Long> contents = new LinkedHashMap<>();
        if (media.items != null) media.items.collect(cast(contents));
        if (media.fluids != null) media.fluids.collect(cast(contents));
        if (media.chemicals != null) media.chemicals.collect(cast(contents));
        return contents.isEmpty();
    }

    /**
     * The kinds of item worth trying to fill a disk with: a disk that takes only listed items gets those (and their
     * variants), found in the network's index; otherwise every kind stored (the disk's filter, if any, sorts them out).
     */
    private static java.util.Collection<net.neoforged.neoforge.transfer.item.ItemResource> fillCandidates(
            dev.ironvault.network.StorageNetwork network, dev.ironvault.storage.DiskFilter filter) {
        if (filter.whitelist() && filter.tags().isEmpty() && !filter.isEmpty()) {
            java.util.Set<net.neoforged.neoforge.transfer.item.ItemResource> found = new java.util.LinkedHashSet<>();
            for (ItemStack listed : filter.items()) if (!listed.isEmpty()) found.addAll(network.itemVariants(listed.getItem()));
            return found;
        }
        return java.util.List.copyOf(network.itemTotals().keySet());
    }

    /** Moves what's on the disk into the network, as much as it takes. @return how much moved. */
    private static long emptyInto(dev.ironvault.network.StorageNetwork network, DiskMedia media) {
        long moved = 0;
        if (media.items != null) {
            long budget = IO_ITEMS;
            Map<net.neoforged.neoforge.transfer.item.ItemResource, Long> contents = new LinkedHashMap<>();
            media.items.collect(contents);
            for (var e : contents.entrySet()) {
                if (budget <= 0) break;
                long fits = network.insert(e.getKey(), Math.min(budget, e.getValue()), true);
                long taken = fits > 0 ? media.items.extract(e.getKey(), fits, false) : 0;
                long stored = taken > 0 ? network.insert(e.getKey(), taken, false) : 0;
                if (stored < taken) media.items.insert(e.getKey(), taken - stored, false);
                budget -= stored;
                moved += stored;
            }
        }
        if (media.fluids != null) {
            long budget = IO_FLUID;
            Map<net.neoforged.neoforge.transfer.fluid.FluidResource, Long> contents = new LinkedHashMap<>();
            media.fluids.collect(contents);
            for (var e : contents.entrySet()) {
                if (budget <= 0) break;
                long fits = network.insertFluid(e.getKey(), Math.min(budget, e.getValue()), true);
                long taken = fits > 0 ? media.fluids.extract(e.getKey(), fits, false) : 0;
                long stored = taken > 0 ? network.insertFluid(e.getKey(), taken, false) : 0;
                if (stored < taken) media.fluids.insert(e.getKey(), taken - stored, false);
                budget -= stored;
                moved += stored;
            }
        }
        if (media.chemicals != null) {
            long budget = IO_FLUID;
            Map<dev.ironvault.storage.ChemicalResource, Long> contents = new LinkedHashMap<>();
            media.chemicals.collect(contents);
            for (var e : contents.entrySet()) {
                if (budget <= 0) break;
                long fits = network.insertChemical(e.getKey(), Math.min(budget, e.getValue()), true);
                long taken = fits > 0 ? media.chemicals.extract(e.getKey(), fits, false) : 0;
                long stored = taken > 0 ? network.insertChemical(e.getKey(), taken, false) : 0;
                if (stored < taken) media.chemicals.insert(e.getKey(), taken - stored, false);
                budget -= stored;
                moved += stored;
            }
        }
        return moved;
    }

    /** Fills the disk from the network with what it takes (its own filter applies). @return how much moved. */
    private static long fillFrom(dev.ironvault.network.StorageNetwork network, DiskMedia media, dev.ironvault.storage.DiskFilter filter) {
        long moved = 0;
        if (media.items != null) {
            long budget = IO_ITEMS;
            for (var res : fillCandidates(network, filter)) {
                if (budget <= 0) break;
                long have = network.count(res);
                if (have <= 0) continue;
                long fits = media.items.insert(res, Math.min(budget, have), true);
                long got = fits > 0 ? network.extract(res, fits, false) : 0;
                long put = got > 0 ? media.items.insert(res, got, false) : 0;
                if (put < got) network.insert(res, got - put, false);
                budget -= put;
                moved += put;
            }
        }
        if (media.fluids != null) {
            long budget = IO_FLUID;
            for (var e : network.fluidSnapshot().entrySet()) {
                if (budget <= 0) break;
                long fits = media.fluids.insert(e.getKey(), Math.min(budget, e.getValue()), true);
                long got = fits > 0 ? network.extractFluid(e.getKey(), fits, false) : 0;
                long put = got > 0 ? media.fluids.insert(e.getKey(), got, false) : 0;
                if (put < got) network.insertFluid(e.getKey(), got - put, false);
                budget -= put;
                moved += put;
            }
        }
        if (media.chemicals != null) {
            long budget = IO_FLUID;
            for (var e : network.chemicalSnapshot().entrySet()) {
                if (budget <= 0) break;
                long fits = media.chemicals.insert(e.getKey(), Math.min(budget, e.getValue()), true);
                long got = fits > 0 ? network.extractChemical(e.getKey(), fits, false) : 0;
                long put = got > 0 ? media.chemicals.insert(e.getKey(), got, false) : 0;
                if (put < got) network.insertChemical(e.getKey(), got - put, false);
                budget -= put;
                moved += put;
            }
        }
        return moved;
    }

    /**
     * What pipes see while it works as an IO Port: disks go into the top slot, finished ones come out of the second.
     * Nothing in or out while it moves disk to disk.
     */
    private final net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> pipes =
            new net.neoforged.neoforge.transfer.DelegatingResourceHandler<>(net.neoforged.neoforge.transfer.item.VanillaContainerWrapper.of(slots)) {
                @Override
                public int insert(int index, net.neoforged.neoforge.transfer.item.ItemResource resource, int amount,
                                  net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
                    return ioMode != IoMode.MOVE && index == DISK ? super.insert(index, resource, amount, transaction) : 0;
                }

                @Override
                public int insert(net.neoforged.neoforge.transfer.item.ItemResource resource, int amount,
                                  net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
                    return insert(DISK, resource, amount, transaction);
                }

                @Override
                public int extract(int index, net.neoforged.neoforge.transfer.item.ItemResource resource, int amount,
                                   net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
                    return ioMode != IoMode.MOVE && index == TARGET ? super.extract(index, resource, amount, transaction) : 0;
                }

                @Override
                public int extract(net.neoforged.neoforge.transfer.item.ItemResource resource, int amount,
                                   net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
                    return extract(TARGET, resource, amount, transaction);
                }
            };

    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> pipes() {
        return pipes;
    }

    public ItemStack disk() {
        return slots.getItem(DISK);
    }

    // ------------------------------------------------------------------ the filter

    /** Whether the disk in the top slot has a filter the workbench can set: an Iron Vault disk, or an AE2 cell. */
    public static boolean editable(ItemStack stack) {
        return stack.getItem() instanceof StorageDiskItem || ForeignCells.canPartition(stack);
    }

    /** The listed slots as the window shows them: the disk's filter, or an AE2 cell's partition list. */
    public static List<ItemStack> listed(ItemStack stack) {
        if (stack.getItem() instanceof StorageDiskItem) return DiskFilter.of(stack).items();
        return ForeignCells.partition(stack);
    }

    private void update(java.util.function.UnaryOperator<DiskFilter> change) {
        ItemStack stack = disk();
        if (!(stack.getItem() instanceof StorageDiskItem)) return;
        DiskFilter.set(stack, change.apply(DiskFilter.of(stack)));
        setChanged();
    }

    public void setFilterSlot(int slot, ItemStack ghost) {
        ItemStack stack = disk();
        if (stack.getItem() instanceof StorageDiskItem) {
            update(f -> f.withSlot(slot, ghost));
        } else if (ForeignCells.canPartition(stack)) {
            ForeignCells.setPartition(stack, slot, ghost);
            setChanged();
        }
    }

    public void toggleWhitelist() {
        update(f -> f.withWhitelist(!f.whitelist()));
    }

    public void toggleExact() {
        update(f -> f.withExact(!f.exact()));
    }

    public void setTags(String text) {
        update(f -> f.withTags(text));
    }

    /** Empties the list (an AE2 cell's partition too). */
    public void clearFilter() {
        ItemStack stack = disk();
        if (stack.getItem() instanceof StorageDiskItem) {
            update(DiskFilter::cleared);
        } else if (ForeignCells.canPartition(stack)) {
            for (int i = 0, n = ForeignCells.partition(stack).size(); i < n; i++) ForeignCells.setPartition(stack, i, ItemStack.EMPTY);
            setChanged();
        }
    }

    /** Lists what the disk holds now, as an allow list (AE2's "partition from contents"). */
    public void filterFromContents() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        ItemStack stack = disk();
        if (!editable(stack)) return;
        DiskMedia media = DiskMedia.of(stack, serverLevel.getServer(), false);
        if (media == null) return;
        Map<Resource, Long> contents = new LinkedHashMap<>();
        if (media.items != null) media.items.collect(cast(contents));
        if (media.fluids != null) media.fluids.collect(cast(contents));
        if (media.chemicals != null) media.chemicals.collect(cast(contents));
        if (stack.getItem() instanceof StorageDiskItem) {
            update(f -> f.fromContents(DiskFilter.ghosts(contents)));
            return;
        }
        List<ItemStack> ghosts = new ArrayList<>();
        for (Resource r : contents.keySet()) {
            if (r instanceof net.neoforged.neoforge.transfer.item.ItemResource item) ghosts.add(item.toStack(1));
            else if (r instanceof net.neoforged.neoforge.transfer.fluid.FluidResource fluid) ghosts.add(dev.ironvault.crafting.GhostFluid.stack(fluid, 1000));
        }
        int size = ForeignCells.partition(stack).size();
        for (int i = 0; i < size; i++) ForeignCells.setPartition(stack, i, i < ghosts.size() ? ghosts.get(i) : ItemStack.EMPTY);
        setChanged();
    }

    @SuppressWarnings("unchecked")
    private static <R extends Resource> Map<R, Long> cast(Map<Resource, Long> map) {
        return (Map<R, Long>) (Map<?, Long>) map;
    }

    // ------------------------------------------------------------------ moving contents

    /**
     * Moves everything on the top disk into the one beside it, as much as fits there: its own filter (or an AE2
     * cell's partition) and its type limit apply. What doesn't fit stays where it was.
     */
    public MoveResult moveContents() {
        if (!(level instanceof ServerLevel serverLevel)) return MoveResult.of(Outcome.NO_DISK);
        ItemStack fromStack = slots.getItem(DISK);
        ItemStack toStack = slots.getItem(TARGET);
        if (fromStack.isEmpty() || toStack.isEmpty()) return MoveResult.of(Outcome.NO_DISK);
        DiskMedia from = DiskMedia.of(fromStack, serverLevel.getServer(), false);
        DiskMedia to = DiskMedia.of(toStack, serverLevel.getServer(), true);
        if (from == null || to == null) return MoveResult.of(Outcome.NO_DISK);
        if (from.identity == to.identity) return MoveResult.of(Outcome.SAME_DISK);
        boolean items = from.items != null && to.items != null;
        boolean fluids = from.fluids != null && to.fluids != null;
        boolean chemicals = from.chemicals != null && to.chemicals != null;
        if (!items && !fluids && !chemicals) return MoveResult.of(Outcome.KINDS_DIFFER);
        long[] itemCounts = items ? move(from.items, to.items) : new long[2];
        long[] fluidCounts = fluids ? move(from.fluids, to.fluids) : new long[2];
        if (chemicals) {
            // Chemicals count with fluids: both in millibuckets
            long[] chemicalCounts = move(from.chemicals, to.chemicals);
            fluidCounts[0] += chemicalCounts[0];
            fluidCounts[1] += chemicalCounts[1];
        }
        from.finish();
        to.finish();
        slots.setChanged();
        long moved = itemCounts[0] + fluidCounts[0];
        long left = itemCounts[1] + fluidCounts[1];
        Outcome outcome = moved == 0 && left == 0 ? Outcome.EMPTY : moved == 0 ? Outcome.NOTHING_FIT : left > 0 ? Outcome.PARTLY : Outcome.MOVED;
        return new MoveResult(outcome, itemCounts[0], itemCounts[1], fluidCounts[0], fluidCounts[1]);
    }

    /** Moves each kind of thing across, as much as the target takes. Returns {moved, left behind}. */
    private static <R extends Resource> long[] move(ResourceStorage<R> from, ResourceStorage<R> to) {
        Map<R, Long> contents = new LinkedHashMap<>();
        from.collect(contents);
        long moved = 0;
        long left = 0;
        for (Map.Entry<R, Long> e : contents.entrySet()) {
            R resource = e.getKey();
            long amount = e.getValue();
            long fits = to.insert(resource, amount, true);
            long taken = fits > 0 ? from.extract(resource, fits, false) : 0;
            long put = taken > 0 ? to.insert(resource, taken, false) : 0;
            // Should the target take less than it said it would, the rest goes back where it came from
            if (put < taken) from.insert(resource, taken - put, false);
            moved += put;
            left += Math.max(0, amount - put);
        }
        return new long[] {moved, left};
    }

    // ------------------------------------------------------------------ block entity

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("slots"), slots.getItems());
        if (ioMode != IoMode.MOVE) output.putString("io_mode", ioMode.name());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        slots.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("slots"), slots.getItems());
        try {
            ioMode = IoMode.valueOf(input.getStringOr("io_mode", "MOVE"));
        } catch (IllegalArgumentException e) {
            ioMode = IoMode.MOVE;
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, slots);
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new DiskWorkbenchMenu(id, inventory, slots, this);
    }
}
