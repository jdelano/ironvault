package dev.ironvault.block.entity;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.AntennaMenu;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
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
import org.jspecify.annotations.Nullable;

/** Gives its network a wireless range; Range and Dimensional Upgrades extend it. */
public class AntennaBlockEntity extends BlockEntity implements MenuProvider, PowerConsumer, QuickInsertTarget {
    public static final int BASE_RANGE = 64;
    public static final int RANGE_PER_UPGRADE = 64;

    private final SimpleContainer upgrades = new SimpleContainer(UpgradeItem.SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem u && u.type().forWireless();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            AntennaBlockEntity.this.setChanged();
        }
    };

    public AntennaBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANTENNA.get(), pos, state);
    }

    public Container getUpgrades() {
        return upgrades;
    }

    /** Range in blocks, or -1 for unlimited (any distance, any dimension). */
    public static int range(Container upgrades) {
        if (UpgradeItem.count(upgrades, UpgradeItem.Type.DIMENSIONAL) > 0) return -1;
        return BASE_RANGE + RANGE_PER_UPGRADE * UpgradeItem.count(upgrades, UpgradeItem.Type.RANGE);
    }

    public int range() {
        return range(upgrades);
    }

    /** 2 FE/t, plus 1 FE/t per card. */
    @Override
    public int energyUpkeep() {
        return 2 + UpgradeItem.count(upgrades, UpgradeItem.Type.RANGE) + 4 * UpgradeItem.count(upgrades, UpgradeItem.Type.DIMENSIONAL);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, upgrades.getItems());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input, upgrades.getItems());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, upgrades);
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
        return new AntennaMenu(id, inventory, upgrades, this);
    }
    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        return QuickInsertTarget.insertOne(upgrades, stack);
    }

    @Override
    public Component quickInsertName() {
        return getBlockState().getBlock().getName();
    }

}
