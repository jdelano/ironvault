package dev.ironvault.block.entity;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.compat.ForeignCells;
import dev.ironvault.item.EnergyDiskItem;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.storage.DiskEnergy;
import dev.ironvault.storage.EnergyDiskSavedData;
import dev.ironvault.menu.DiskDriveMenu;
import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.network.StorageProvider;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.storage.DiskFilter;
import dev.ironvault.storage.DiskSavedData;
import dev.ironvault.storage.DiskStorage;
import dev.ironvault.storage.FluidDiskSavedData;
import dev.ironvault.storage.FluidDiskStorage;
import dev.ironvault.storage.InventoryStorage;
import dev.ironvault.storage.MountedCell;
import dev.ironvault.storage.ResourceInventory;
import dev.ironvault.storage.StorageFilter;
import dev.ironvault.storage.VoidStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.jspecify.annotations.Nullable;

/**
 * A Disk Drive holds 10 disks; an Advanced Disk Drive holds 20 and has settings (a filter, a priority, exact matching
 * and voiding overflow). Both fronts have 10 bays; on the advanced drive each bay stands for a pair of slots.
 * <p>
 * With Applied Energistics 2 installed, its storage cells go in the same slots ({@link ForeignCells}). Each one is
 * mounted while it sits in its slot, and its changes are written back to the cell item before it leaves the slot, when
 * the drive is saved, and once a second.
 */
public class DiskDriveBlockEntity extends BlockEntity implements MenuProvider, StorageProvider, PowerConsumer, QuickInsertTarget {
    public static final int SLOTS = 10;
    public static final int ADVANCED_SLOTS = 20;
    /** Bays on the front (both drives). */
    public static final int BAYS = 10;
    /** What the front shows: per bay, the disk kind ("iron", "gold_fluid"...) and its light, or null when empty. */
    public static final ModelProperty<RenderState> RENDER_STATE = new ModelProperty<>();

    public record RenderState(@Nullable String[] disks, @Nullable String[] lights) {
    }

    private final SimpleContainer disks = new SimpleContainer(ADVANCED_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot < slots() && isMedia(stack);
        }

        // A cell's unsaved changes go onto the item before it leaves its slot
        @Override
        public ItemStack removeItem(int slot, int count) {
            flushCell(slot);
            return super.removeItem(slot, count);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            flushCell(slot);
            ItemStack taken = super.removeItemNoUpdate(slot);
            upkeep = -1;
            energyDisks = null;
            StorageNetwork.storagesChanged(level, worldPosition);
            return taken;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            flushCell(slot);
            super.setItem(slot, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean stillValid(Player player) {
            return !isRemoved() && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            DiskDriveBlockEntity.this.setChanged();
            usageDirty = true;
            syncDirty = true;
            upkeep = -1;
            energyDisks = null;
            // A disk went in or out: the network's storages are different
            StorageNetwork.storagesChanged(level, worldPosition);
        }
    };
    private boolean usageDirty = true;
    /** The drive's upkeep and its FE disks, kept until a disk goes in or out (the network asks every tick). */
    private int upkeep = -1;
    private @Nullable List<DiskEnergy> energyDisks;
    /** Other mods' cells in the slots, mounted while they stay there (see {@link #cell}). */
    private final @Nullable MountedCell[] cells = new MountedCell[ADVANCED_SLOTS];
    /** The light each cell's bay last showed, to re-send the front when one changes. */
    private final String[] cellLights = new String[ADVANCED_SLOTS];
    private boolean cellsDirty;
    /** The front needs re-sending to clients (a disk went in or out, or a light changed). */
    private boolean syncDirty;
    /** What the drive's disks let in, and whether listed overflow is destroyed. */
    private final StorageFilter filter = new StorageFilter(this::settingsChanged);
    /** Drives with a higher priority fill first; the default puts disks ahead of a Storage Bus (0). */
    private int priority = InventoryStorage.DEFAULT_PRIORITY;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case 0 -> filter.isWhitelist() ? 1 : 0;
                case 1 -> priority + MAX_PRIORITY; // kept non-negative for syncing
                case 2 -> filter.isExact() ? 1 : 0;
                default -> filter.voidsExcess() ? 1 : 0;
            };
        }

        @Override
        public void set(int id, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };
    public static final int MAX_PRIORITY = 999;
    public static final int DATA_COUNT = 4;

    public DiskDriveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISK_DRIVE.get(), pos, state);
    }
    /** Removed (broken, replaced, or its chunk unloaded): the network stops using what it offered at once. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        dev.ironvault.network.StorageNetwork.storagesChanged(level, worldPosition);
    }


    public boolean isAdvanced() {
        return getBlockState().is(dev.ironvault.setup.ModBlocks.ADVANCED_DISK_DRIVE.get());
    }

    /** What goes in a drive slot: an Iron Vault disk (items, fluids, FE or an Infinite Disk), or another mod's storage cell. */
    public static boolean isMedia(ItemStack stack) {
        return stack.getItem() instanceof StorageDiskItem || stack.getItem() instanceof EnergyDiskItem
                || stack.getItem() instanceof dev.ironvault.item.InfiniteDiskItem || ForeignCells.isCell(stack);
    }

    /** How full the disk or cell is, 0 to 1, as the item says (on the client, what the server last sent). */
    public static double fill(ItemStack stack) {
        if (stack.getItem() instanceof EnergyDiskItem) return EnergyDiskItem.fillFraction(stack);
        if (stack.getItem() instanceof dev.ironvault.item.InfiniteDiskItem) return 0;
        return stack.getItem() instanceof StorageDiskItem ? StorageDiskItem.fillFraction(stack) : ForeignCells.info(stack).fill();
    }

    /** The FE disks in the drive, for the network's FE store. */
    public void provideEnergyDisks(Consumer<DiskEnergy> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (energyDisks == null) {
            List<DiskEnergy> list = new ArrayList<>();
            EnergyDiskSavedData data = null;
            for (int i = 0; i < slots(); i++) {
                ItemStack stack = disks.getItem(i);
                if (!(stack.getItem() instanceof EnergyDiskItem disk)) continue;
                if (data == null) data = EnergyDiskSavedData.get(serverLevel.getServer());
                list.add(data.handler(ensureId(stack), disk.capacity()));
            }
            energyDisks = list;
        }
        energyDisks.forEach(consumer);
    }

    /** The cell in a slot, mounted on first use and kept until a different item is in the slot. Server side only. */
    private @Nullable MountedCell cell(int slot) {
        ItemStack stack = disks.getItem(slot);
        MountedCell cell = cells[slot];
        if (cell != null && cell.stack() == stack) return cell;
        cells[slot] = cell = level instanceof ServerLevel && ForeignCells.isCell(stack) ? ForeignCells.mount(stack, this::cellChanged) : null;
        return cell;
    }

    private void cellChanged() {
        cellsDirty = true;
        setChanged();
    }

    private void flushCell(int slot) {
        MountedCell cell = cells[slot];
        if (cell != null && cell.stack() == disks.getItem(slot)) cell.flush();
        cells[slot] = null;
    }

    private void flushCells() {
        for (int i = 0; i < cells.length; i++) {
            MountedCell cell = cells[i];
            if (cell != null && cell.stack() == disks.getItem(i)) cell.flush();
        }
    }

    /** How many disks it holds: 10, or 20 in an Advanced Disk Drive. */
    public int slots() {
        return isAdvanced() ? ADVANCED_SLOTS : SLOTS;
    }

    /** Which front bay shows a slot's disk: each its own, or on the advanced drive one per pair of slots. */
    public static int bay(int slot, boolean advanced) {
        return advanced ? slot / 2 : slot;
    }

    /** 1 FE/t for the drive (2 for the advanced one) plus 1 FE/t per disk. */
    @Override
    public int energyUpkeep() {
        if (upkeep < 0) {
            int disks = 0;
            for (int i = 0; i < slots(); i++) {
                if (isMedia(this.disks.getItem(i))) disks++;
            }
            upkeep = (isAdvanced() ? 2 : 1) + disks;
        }
        return upkeep;
    }

    public SimpleContainer getDisks() {
        return disks;
    }

    public StorageFilter filter() {
        return filter;
    }

    public int priority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = Mth.clamp(priority, -MAX_PRIORITY, MAX_PRIORITY);
        settingsChanged();
    }

    /** The filter, void excess or priority changed: the network sorts and filters its storages by them. */
    private void settingsChanged() {
        setChanged();
        StorageNetwork.storagesChanged(level, worldPosition);
    }

    public void addPriority(int delta) {
        setPriority(priority + delta);
    }

    /**
     * Each disk lets in what the filter allows; with void excess on, a sink after them takes listed overflow. Only the
     * Advanced Disk Drive has settings: a plain drive takes anything at the default priority.
     */
    @Override
    public void provideStorages(Consumer<ItemStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        boolean advanced = isAdvanced();
        DiskSavedData data = DiskSavedData.get(serverLevel.getServer());
        List<ItemStorage> list = new ArrayList<>();
        for (int i = 0; i < slots(); i++) {
            ItemStack stack = disks.getItem(i);
            MountedCell cell = cell(i);
            if (cell != null) {
                cell.provide(list::add, f -> { }, advanced ? filter::accepts : r -> true, advanced ? filter::accepts : r -> true,
                        advanced ? priority : InventoryStorage.DEFAULT_PRIORITY);
                continue;
            }
            if (stack.getItem() instanceof dev.ironvault.item.InfiniteDiskItem infinite) {
                if (!infinite.isFluid()) consumer.accept(infinite.itemStorage());
                continue;
            }
            if (!(stack.getItem() instanceof StorageDiskItem disk) || disk.kind() != dev.ironvault.storage.DiskKind.ITEM) continue;
            DiskStorage storage = new DiskStorage(data.getOrCreate(ensureId(stack)), disk.tier(), () -> usageDirty = true);
            storage.withDiskFilter(DiskFilter.of(stack));
            if (advanced) storage.configure(filter::accepts, priority);
            list.add(storage);
        }
        list.forEach(consumer);
        if (advanced && filter.voids() && !list.isEmpty()) consumer.accept(new VoidStorage.ForItems(list, filter::listed, priority));
    }

    @Override
    public void provideFluidStorages(Consumer<FluidStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        boolean advanced = isAdvanced();
        FluidDiskSavedData data = FluidDiskSavedData.get(serverLevel.getServer());
        List<FluidStorage> list = new ArrayList<>();
        for (int i = 0; i < slots(); i++) {
            ItemStack stack = disks.getItem(i);
            MountedCell cell = cell(i);
            if (cell != null) {
                cell.provide(s -> { }, list::add, advanced ? filter::accepts : r -> true, advanced ? filter::accepts : r -> true,
                        advanced ? priority : InventoryStorage.DEFAULT_PRIORITY);
                continue;
            }
            if (stack.getItem() instanceof dev.ironvault.item.InfiniteDiskItem infinite) {
                if (infinite.isFluid()) consumer.accept(infinite.fluidStorage());
                continue;
            }
            if (!(stack.getItem() instanceof StorageDiskItem disk) || !disk.isFluid()) continue;
            FluidDiskStorage storage = new FluidDiskStorage(data.getOrCreate(ensureId(stack)), disk.tier(), () -> usageDirty = true);
            storage.withDiskFilter(DiskFilter.of(stack));
            if (advanced) storage.configure(filter::accepts, priority);
            list.add(storage);
        }
        list.forEach(consumer);
        if (advanced && filter.voids() && !list.isEmpty()) consumer.accept(new VoidStorage.ForFluids(list, filter::listed, priority));
    }

    @Override
    public void provideChemicalStorages(Consumer<dev.ironvault.network.ChemicalStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        boolean advanced = isAdvanced();
        var data = dev.ironvault.storage.ChemicalDiskSavedData.get(serverLevel.getServer());
        List<dev.ironvault.network.ChemicalStorage> list = new ArrayList<>();
        for (int i = 0; i < slots(); i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk) || disk.kind() != dev.ironvault.storage.DiskKind.CHEMICAL) continue;
            var storage = new dev.ironvault.storage.ChemicalDiskStorage(data.getOrCreate(ensureId(stack)), disk.tier(), () -> usageDirty = true);
            storage.withDiskFilter(DiskFilter.of(stack));
            if (advanced) storage.configure(filter::accepts, priority);
            list.add(storage);
        }
        list.forEach(consumer);
        if (advanced && filter.voids() && !list.isEmpty()) consumer.accept(new VoidStorage.ForChemicals(list, filter::listed, priority));
    }

    private UUID ensureId(ItemStack stack) {
        UUID id = stack.get(ModComponents.DISK_ID.get());
        if (id == null) {
            id = UUID.randomUUID();
            stack.set(ModComponents.DISK_ID.get(), id);
            setChanged();
        }
        return id;
    }

    /** Refreshes the fill level shown on each disk's tooltip and light, at most once a second, and syncs the front. */
    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (syncDirty) {
            syncDirty = false;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        if (serverLevel.getGameTime() % 20 != 0) return;
        if (cellsDirty) {
            cellsDirty = false;
            refreshCells();
        }
        refreshEnergyDisks(serverLevel);
        if (!usageDirty) return;
        usageDirty = false;
        for (int i = 0; i < slots(); i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk)) continue;
            ResourceInventory<?> inv = disk.kind().files(serverLevel.getServer()).getOrCreate(ensureId(stack));
            ModComponents.DiskUsage usage = new ModComponents.DiskUsage(inv.total(), inv.types());
            if (!usage.equals(stack.get(ModComponents.DISK_USAGE.get()))) {
                String light = light(stack);
                stack.set(ModComponents.DISK_USAGE.get(), usage);
                setChanged();
                if (!light.equals(light(stack))) syncDirty = true;
            }
        }
    }

    /** Copies each FE disk's charge onto its stack (for its tooltip, charge bar and light): it changes without the drive knowing. */
    private void refreshEnergyDisks(ServerLevel serverLevel) {
        EnergyDiskSavedData data = null;
        for (int i = 0; i < slots(); i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof EnergyDiskItem)) continue;
            if (data == null) data = EnergyDiskSavedData.get(serverLevel.getServer());
            ModComponents.DiskUsage usage = new ModComponents.DiskUsage(data.get(ensureId(stack)), 0);
            if (usage.equals(stack.get(ModComponents.DISK_USAGE.get()))) continue;
            String light = light(stack);
            stack.set(ModComponents.DISK_USAGE.get(), usage);
            setChanged();
            if (!light.equals(light(stack))) syncDirty = true;
        }
    }

    /** Writes the cells' changes to their items (so their tooltips and the window catch up) and re-sends the front if a light changed. */
    private void refreshCells() {
        for (int i = 0; i < slots(); i++) {
            MountedCell cell = cells[i];
            if (cell == null || cell.stack() != disks.getItem(i)) continue;
            if (cell.flush()) setChanged();
            String light = light(cell.fill());
            if (!light.equals(cellLights[i])) {
                cellLights[i] = light;
                syncDirty = true;
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        flushCells();
        net.minecraft.world.ContainerHelper.saveAllItems(output, disks.getItems());
        filter.save(output);
        if (priority != InventoryStorage.DEFAULT_PRIORITY) output.putInt("priority", priority);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        disks.getItems().clear();
        net.minecraft.world.ContainerHelper.loadAllItems(input, disks.getItems());
        filter.load(input);
        priority = Mth.clamp(input.getIntOr("priority", InventoryStorage.DEFAULT_PRIORITY), -MAX_PRIORITY, MAX_PRIORITY);
        upkeep = -1;
        energyDisks = null;
        StorageNetwork.storagesChanged(level, worldPosition);
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        }
    }

    // ------------------------------------------------------------------ front panel

    /** Green under 75% full, amber under 95%, red above (as in the drive's window). An FE disk shows its charge instead. */
    private static String light(ItemStack stack) {
        if (stack.getItem() instanceof EnergyDiskItem) return energyLight(EnergyDiskItem.fillFraction(stack));
        return light(fill(stack));
    }

    /** An FE disk's light: green with a quarter of its charge or more, amber with less, red when empty. */
    public static String energyLight(double charge) {
        return charge >= 0.25 ? "green" : charge > 0 ? "amber" : "red";
    }

    private static String light(double fill) {
        return fill < 0.75 ? "green" : fill < 0.95 ? "amber" : "red";
    }

    private static int lightRank(@Nullable String light) {
        return light == null ? -1 : switch (light) {
            case "red" -> 2;
            case "amber" -> 1;
            default -> 0;
        };
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Each bay shows its disk (the first of its pair on the advanced drive) and the fuller light of the pair. */
    @Override
    public ModelData getModelData() {
        String[] kinds = new String[BAYS];
        String[] lights = new String[BAYS];
        boolean advanced = isAdvanced();
        for (int i = 0; i < slots(); i++) {
            ItemStack stack = disks.getItem(i);
            String kind = stack.getItem() instanceof StorageDiskItem disk ? disk.tier().getSerializedName() + (disk.isFluid() ? "_fluid" : disk.kind() == dev.ironvault.storage.DiskKind.CHEMICAL ? "_chemical" : "")
                    : stack.getItem() instanceof EnergyDiskItem energy ? energy.tier().getSerializedName() + "_energy"
                    : stack.getItem() instanceof dev.ironvault.item.InfiniteDiskItem infinite ? (infinite.isFluid() ? "infinite_fluid" : "infinite")
                    : ForeignCells.isCell(stack) ? "cell" : null;
            if (kind == null) continue;
            int bay = bay(i, advanced);
            if (kinds[bay] == null) kinds[bay] = kind;
            String light = light(stack);
            if (lightRank(light) > lightRank(lights[bay])) lights[bay] = light;
        }
        return ModelData.builder().with(RENDER_STATE, new RenderState(kinds, lights)).build();
    }

    /** Broken, it keeps its disks in its item, like a shulker box (see {@link #collectImplicitComponents}). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        flushCells();
    }

    public boolean hasDisks() {
        return !disks.isEmpty();
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter components) {
        super.applyImplicitComponents(components);
        var contents = components.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (contents != null) contents.copyInto(disks.getItems());
        if (level != null) dev.ironvault.block.DeviceSettings.apply(components, level.registryAccess(), input -> {
            filter.load(input);
            priority = Mth.clamp(input.getIntOr("priority", InventoryStorage.DEFAULT_PRIORITY), -MAX_PRIORITY, MAX_PRIORITY);
            settingsChanged();
        });
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        flushCells();
        if (!disks.isEmpty()) {
            components.set(net.minecraft.core.component.DataComponents.CONTAINER,
                    net.minecraft.world.item.component.ItemContainerContents.fromItems(disks.getItems()));
        }
        // The Advanced Disk Drive's filter and priority go too
        if (level != null) dev.ironvault.block.DeviceSettings.collect(components, level.registryAccess(), output -> {
            filter.save(output);
            if (priority != InventoryStorage.DEFAULT_PRIORITY) output.putInt("priority", priority);
        });
    }

    @Override
    public void removeComponentsFromTag(net.minecraft.world.level.storage.ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("Items");
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new DiskDriveMenu(id, inventory, disks, filter.items(), data, this, isAdvanced(), filter.tags().text());
    }
    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        return isMedia(stack) ? QuickInsertTarget.insertOne(disks, stack) : QuickInsertTarget.Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getBlockState().getBlock().getName();
    }

}
