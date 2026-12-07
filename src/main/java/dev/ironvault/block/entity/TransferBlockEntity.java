package dev.ironvault.block.entity;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.TransferMenu;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/** Base for the Importer and Exporter: a 9-slot filter, a mode, and a periodic transfer. */
public abstract class TransferBlockEntity extends FacingInventoryBlockEntity implements MenuProvider, PowerConsumer {
    public static final int FILTER_SLOTS = 9;
    /** Ticks between transfers, by number of Speed Upgrades (0-4). */
    private static final int[] INTERVALS = {10, 6, 4, 2, 1};
    /** Items moved per transfer without Stack Upgrades; each Stack Upgrade doubles it. */
    public static final int BASE_ITEMS_PER_TRANSFER = 16;

    protected final SimpleContainer filter = new SimpleContainer(FILTER_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            TransferBlockEntity.this.setChanged();
        }
    };
    protected final SimpleContainer upgrades = new SimpleContainer(UpgradeItem.SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem u && !u.type().forWireless();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            TransferBlockEntity.this.setChanged();
        }
    };
    /** True: only filtered items. False: everything except filtered items. */
    protected boolean whitelist;
    private int cooldown;

    protected final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return whitelist ? 1 : 0;
        }

        @Override
        public void set(int id, int value) {
            whitelist = value != 0;
            setChanged();
        }

        @Override
        public int getCount() {
            return 1;
        }
    };

    protected TransferBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, boolean defaultWhitelist) {
        super(type, pos, state);
        this.whitelist = defaultWhitelist;
    }

    public abstract boolean isImporter();

    /** 2 FE/t, plus 1 FE/t per installed upgrade. */
    @Override
    public int energyUpkeep() {
        return 2 + UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED) + UpgradeItem.count(upgrades, UpgradeItem.Type.STACK);
    }

    public int interval() {
        return INTERVALS[Math.min(4, UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED))];
    }

    public int itemsPerTransfer() {
        return BASE_ITEMS_PER_TRANSFER << Math.min(4, UpgradeItem.count(upgrades, UpgradeItem.Type.STACK));
    }

    public SimpleContainer getUpgrades() {
        return upgrades;
    }

    /** Moves items between the network and the faced inventory; returns true if anything moved. */
    protected abstract boolean transfer(StorageNetwork network, ResourceHandler<ItemResource> target);

    public void serverTick() {
        if (level == null || --cooldown > 0) return;
        cooldown = interval();
        StorageNetwork network = NetworkManager.get(level, worldPosition);
        ResourceHandler<ItemResource> target = getTargetHandler();
        if (network != null && target != null && network.isPowered()) transfer(network, target);
    }

    public void setFilter(int slot, ItemStack stack) {
        filter.setItem(slot, stack.copyWithCount(1));
    }

    public boolean isFilterEmpty() {
        return filter.isEmpty();
    }

    public boolean matchesFilter(ItemResource resource) {
        boolean listed = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack f = filter.getItem(i);
            if (!f.isEmpty() && resource.is(f.getItem())) {
                listed = true;
                break;
            }
        }
        return whitelist == listed;
    }

    public void toggleMode() {
        whitelist = !whitelist;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("filter"), filter.getItems());
        output.putBoolean("whitelist", whitelist);
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        filter.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), filter.getItems());
        whitelist = input.getBooleanOr("whitelist", whitelist);
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TransferMenu(id, inventory, filter, upgrades, data, isImporter(), this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) net.minecraft.world.Containers.dropContents(level, pos, upgrades);
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }
}
