package dev.ironvault.iface;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.setup.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** The Interface and Advanced Interface blocks (see {@link InterfaceLogic}): pipes reach the network on all six sides. */
public class InterfaceBlockEntity extends BlockEntity implements MenuProvider, PowerConsumer, QuickInsertTarget, dev.ironvault.power.EnergySupplier {
    private final InterfaceLogic logic = new InterfaceLogic(new InterfaceLogic.Host() {
        @Override
        public @Nullable Level level() {
            return level;
        }

        @Override
        public BlockPos pos() {
            return worldPosition;
        }

        @Override
        public boolean advanced() {
            return isAdvanced();
        }

        @Override
        public void markChanged() {
            setChanged();
        }
    });

    public InterfaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INTERFACE.get(), pos, state);
    }

    public boolean isAdvanced() {
        return getBlockState().is(ModBlocks.ADVANCED_INTERFACE.get());
    }

    public InterfaceLogic logic() {
        return logic;
    }

    @Override
    public int energyUpkeep() {
        return (isAdvanced() ? 4 : 2) + logic.accelerator().upkeep();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        StorageNetwork network = NetworkManager.get(serverLevel, worldPosition);
        if (network != null && network.isPowered()) {
            logic.serverTick(network);
            logic.accelerator().tick();
        }
        if (network != null && logic.energy().active()) network.supplyEnergy();
    }

    @Override
    public dev.ironvault.power.EnergySupply energySupply() {
        return logic.energy();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        logic.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        logic.load(input);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) return;
        for (ItemStack s : logic.takeDrops()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return InterfaceMenu.server(id, inventory, logic, this::stillValid);
    }

    @Override
    public Result quickInsert(ItemStack stack, Player player) {
        if (UpgradeItem.is(stack, UpgradeItem.Type.ENERGY)) return QuickInsertTarget.insertOne(logic.energy().card(), stack);
        if (UpgradeItem.is(stack, UpgradeItem.Type.ACCELERATOR)) return QuickInsertTarget.insertOne(logic.accelerator().cards(), stack);
        boolean takes = UpgradeItem.is(stack, UpgradeItem.Type.AUTOCRAFTING) || isAdvanced() && UpgradeItem.is(stack, UpgradeItem.Type.STACK);
        return takes ? QuickInsertTarget.insertOne(logic.upgrades(), stack) : Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getDisplayName();
    }
}
