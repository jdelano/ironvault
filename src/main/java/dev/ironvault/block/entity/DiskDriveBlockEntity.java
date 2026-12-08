package dev.ironvault.block.entity;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.menu.DiskDriveMenu;
import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageProvider;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.storage.DiskSavedData;
import dev.ironvault.storage.DiskStorage;
import dev.ironvault.storage.FluidDiskSavedData;
import dev.ironvault.storage.FluidDiskStorage;
import dev.ironvault.storage.InventoryStorage;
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

public class DiskDriveBlockEntity extends BlockEntity implements MenuProvider, StorageProvider, PowerConsumer, QuickInsertTarget {
    public static final int SLOTS = 8;
    /** What the front shows: per slot, the disk kind ("iron", "gold_fluid"...) and its light, or null when empty. */
    public static final ModelProperty<RenderState> RENDER_STATE = new ModelProperty<>();

    public record RenderState(@Nullable String[] disks, @Nullable String[] lights) {
    }

    private final SimpleContainer disks = new SimpleContainer(SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof StorageDiskItem;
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
        }
    };
    private boolean usageDirty = true;
    /** The front needs re-sending to clients (a disk went in or out, or a light changed). */
    private boolean syncDirty;
    /** What the drive's disks let in, and whether listed overflow is destroyed. */
    private final StorageFilter filter = new StorageFilter(this::setChanged);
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

    /** 1 FE/t for the drive plus 1 FE/t per disk. */
    @Override
    public int energyUpkeep() {
        int disks = 0;
        for (int i = 0; i < SLOTS; i++) {
            if (this.disks.getItem(i).getItem() instanceof StorageDiskItem) disks++;
        }
        return 1 + disks;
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
        setChanged();
    }

    public void addPriority(int delta) {
        setPriority(priority + delta);
    }

    /** Each disk lets in what the filter allows; with void excess on, a sink after them takes listed overflow. */
    @Override
    public void provideStorages(Consumer<ItemStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        DiskSavedData data = DiskSavedData.get(serverLevel.getServer());
        List<DiskStorage> list = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk) || disk.isFluid()) continue;
            DiskStorage storage = new DiskStorage(data.getOrCreate(ensureId(stack)), disk.tier(), () -> usageDirty = true);
            storage.configure(filter::accepts, priority);
            list.add(storage);
            consumer.accept(storage);
        }
        if (filter.voids() && !list.isEmpty()) consumer.accept(new VoidStorage.ForItems(list, filter::listed, priority));
    }

    @Override
    public void provideFluidStorages(Consumer<FluidStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        FluidDiskSavedData data = FluidDiskSavedData.get(serverLevel.getServer());
        List<FluidDiskStorage> list = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk) || !disk.isFluid()) continue;
            FluidDiskStorage storage = new FluidDiskStorage(data.getOrCreate(ensureId(stack)), disk.tier(), () -> usageDirty = true);
            storage.configure(filter::accepts, priority);
            list.add(storage);
            consumer.accept(storage);
        }
        if (filter.voids() && !list.isEmpty()) consumer.accept(new VoidStorage.ForFluids(list, filter::listed, priority));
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
        if (!usageDirty || serverLevel.getGameTime() % 20 != 0) return;
        usageDirty = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk)) continue;
            ResourceInventory<?> inv = disk.isFluid() ? FluidDiskSavedData.get(serverLevel.getServer()).getOrCreate(ensureId(stack))
                    : DiskSavedData.get(serverLevel.getServer()).getOrCreate(ensureId(stack));
            ModComponents.DiskUsage usage = new ModComponents.DiskUsage(inv.total(), inv.types());
            if (!usage.equals(stack.get(ModComponents.DISK_USAGE.get()))) {
                String light = light(stack);
                stack.set(ModComponents.DISK_USAGE.get(), usage);
                setChanged();
                if (!light.equals(light(stack))) syncDirty = true;
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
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
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        }
    }

    // ------------------------------------------------------------------ front panel

    /** Green under 75% full, amber under 95%, red above (as in the drive's window). */
    private static String light(ItemStack stack) {
        double fill = StorageDiskItem.fillFraction(stack);
        return fill < 0.75 ? "green" : fill < 0.95 ? "amber" : "red";
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        String[] kinds = new String[SLOTS];
        String[] lights = new String[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk)) continue;
            kinds[i] = disk.tier().getSerializedName() + (disk.isFluid() ? "_fluid" : "");
            lights[i] = light(stack);
        }
        return ModelData.builder().with(RENDER_STATE, new RenderState(kinds, lights)).build();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, disks);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new DiskDriveMenu(id, inventory, disks, filter.items(), data, this, filter.tags().text());
    }
    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        return stack.getItem() instanceof StorageDiskItem ? QuickInsertTarget.insertOne(disks, stack) : QuickInsertTarget.Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getBlockState().getBlock().getName();
    }

}
