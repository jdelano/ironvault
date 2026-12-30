package dev.ironvault.block.entity;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.menu.GridHost;
import dev.ironvault.menu.VaultChestMenu;
import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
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
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** A Vault Chest: one disk slot and a terminal. Its disk counts as network storage if connected. */
public class VaultChestBlockEntity extends BlockEntity implements MenuProvider, GridHost, StorageProvider, QuickInsertTarget {
    private final SimpleContainer disk = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof StorageDiskItem;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack taken = super.removeItemNoUpdate(slot);
            StorageNetwork.storagesChanged(level, worldPosition);
            return taken;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            VaultChestBlockEntity.this.setChanged();
            usageDirty = true;
            // Its disk went in or out: the network's storages are different
            StorageNetwork.storagesChanged(level, worldPosition);
        }
    };
    private boolean usageDirty = true;

    public VaultChestBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VAULT_CHEST.get(), pos, state);
    }
    /** Removed (broken, replaced, or its chunk unloaded): the network stops using what it offered at once. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        dev.ironvault.network.StorageNetwork.storagesChanged(level, worldPosition);
    }


    public SimpleContainer getDisk() {
        return disk;
    }

    @Override
    public void provideStorages(Consumer<ItemStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        ItemStack stack = disk.getItem(0);
        if (!(stack.getItem() instanceof StorageDiskItem item) || item.kind() != dev.ironvault.storage.DiskKind.ITEM) return;
        DiskStorage storage = new DiskStorage(DiskSavedData.get(serverLevel.getServer()).getOrCreate(ensureId(stack)), item.tier(), () -> usageDirty = true);
        storage.withDiskFilter(dev.ironvault.storage.DiskFilter.of(stack));
        consumer.accept(storage);
    }

    /** A Vault Chest holding a fluid disk stores fluids instead. */
    @Override
    public void provideFluidStorages(Consumer<FluidStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        ItemStack stack = disk.getItem(0);
        if (!(stack.getItem() instanceof StorageDiskItem item) || !item.isFluid()) return;
        FluidDiskStorage storage = new FluidDiskStorage(FluidDiskSavedData.get(serverLevel.getServer()).getOrCreate(ensureId(stack)), item.tier(), () -> usageDirty = true);
        storage.withDiskFilter(dev.ironvault.storage.DiskFilter.of(stack));
        consumer.accept(storage);
    }

    /** And one holding a chemical disk stores Mekanism chemicals. */
    @Override
    public void provideChemicalStorages(Consumer<dev.ironvault.network.ChemicalStorage> consumer) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        ItemStack stack = disk.getItem(0);
        if (!(stack.getItem() instanceof StorageDiskItem item) || item.kind() != dev.ironvault.storage.DiskKind.CHEMICAL) return;
        var storage = new dev.ironvault.storage.ChemicalDiskStorage(dev.ironvault.storage.ChemicalDiskSavedData.get(serverLevel.getServer())
                .getOrCreate(ensureId(stack)), item.tier(), () -> usageDirty = true);
        storage.withDiskFilter(dev.ironvault.storage.DiskFilter.of(stack));
        consumer.accept(storage);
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

    public void serverTick() {
        if (!usageDirty || !(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20 != 0) return;
        usageDirty = false;
        ItemStack stack = disk.getItem(0);
        UUID id = stack.get(ModComponents.DISK_ID.get());
        if (!(stack.getItem() instanceof StorageDiskItem item) || id == null) return;
        ResourceInventory<?> inv = item.kind().files(serverLevel.getServer()).getOrCreate(id);
        ModComponents.DiskUsage usage = new ModComponents.DiskUsage(inv.total(), inv.types());
        if (!usage.equals(stack.get(ModComponents.DISK_USAGE.get()))) {
            stack.set(ModComponents.DISK_USAGE.get(), usage);
            setChanged();
        }
    }

    @Override
    public @Nullable StorageNetwork getNetwork() {
        return level == null ? null : NetworkManager.get(level, worldPosition);
    }

    @Override
    public boolean isStillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    // The disk travels with the block item, so a crafted Vault Chest can come with a disk inside.
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(disk.getItems());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(disk.getItems()));
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("Items");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, disk.getItems());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        disk.getItems().clear();
        ContainerHelper.loadAllItems(input, disk.getItems());
        StorageNetwork.storagesChanged(level, worldPosition);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, disk);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new VaultChestMenu(id, inventory, this, disk);
    }
    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        return stack.getItem() instanceof StorageDiskItem ? QuickInsertTarget.insertOne(disk, stack) : QuickInsertTarget.Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getBlockState().getBlock().getName();
    }

}
