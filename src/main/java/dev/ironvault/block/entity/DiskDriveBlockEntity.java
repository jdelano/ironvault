package dev.ironvault.block.entity;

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
import dev.ironvault.storage.ResourceInventory;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import org.jspecify.annotations.Nullable;

public class DiskDriveBlockEntity extends BlockEntity implements MenuProvider, StorageProvider, PowerConsumer {
    public static final int SLOTS = 8;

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
        }
    };
    private boolean usageDirty = true;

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

    @Override
    public void provideStorages(Consumer<ItemStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        DiskSavedData data = DiskSavedData.get(serverLevel.getServer());
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk) || disk.isFluid()) continue;
            consumer.accept(new DiskStorage(data.getOrCreate(ensureId(stack)), disk.tier(), () -> usageDirty = true));
        }
    }

    @Override
    public void provideFluidStorages(Consumer<FluidStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        FluidDiskSavedData data = FluidDiskSavedData.get(serverLevel.getServer());
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk) || !disk.isFluid()) continue;
            consumer.accept(new FluidDiskStorage(data.getOrCreate(ensureId(stack)), disk.tier(), () -> usageDirty = true));
        }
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

    /** Refreshes the fill level shown on each disk's tooltip, at most once a second. */
    public void serverTick() {
        if (!usageDirty || !(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20 != 0) return;
        usageDirty = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = disks.getItem(i);
            if (!(stack.getItem() instanceof StorageDiskItem disk)) continue;
            ResourceInventory<?> inv = disk.isFluid() ? FluidDiskSavedData.get(serverLevel.getServer()).getOrCreate(ensureId(stack))
                    : DiskSavedData.get(serverLevel.getServer()).getOrCreate(ensureId(stack));
            ModComponents.DiskUsage usage = new ModComponents.DiskUsage(inv.total(), inv.types());
            if (!usage.equals(stack.get(ModComponents.DISK_USAGE.get()))) {
                stack.set(ModComponents.DISK_USAGE.get(), usage);
                setChanged();
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        net.minecraft.world.ContainerHelper.saveAllItems(output, disks.getItems());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        disks.getItems().clear();
        net.minecraft.world.ContainerHelper.loadAllItems(input, disks.getItems());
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
        return new DiskDriveMenu(id, inventory, disks);
    }
}
