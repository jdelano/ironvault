package dev.ironvault.crafting;

import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/**
 * The Pattern Provider block, and the Advanced Pattern Provider (36 pattern slots, follows each input's face): feeds
 * machines on any of its six sides (see {@link PatternProviderLogic}).
 */
public class PatternProviderBlockEntity extends BlockEntity implements MenuProvider, PowerConsumer, dev.ironvault.power.EnergySupplier,
        dev.ironvault.block.QuickInsertTarget {
    public static final int PATTERN_SLOTS = PatternProviderLogic.PATTERN_SLOTS;
    private static final Direction[] ALL_SIDES = Direction.values();

    private final PatternProviderLogic logic;

    private PatternProviderLogic.Host host() {
        return new PatternProviderLogic.Host() {
            @Override
            public @Nullable Level level() {
                return level;
            }

            @Override
            public BlockPos pos() {
                return worldPosition;
            }

            @Override
            public Direction[] machineSides() {
                return ALL_SIDES;
            }

            @Override
            public void markChanged() {
                setChanged();
            }

            @Override
            public void signalChanged(Direction side) {
                if (level != null && !level.isClientSide()) level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            }
        };
    }

    public PatternProviderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PATTERN_PROVIDER.get(), pos, state);
        this.logic = new PatternProviderLogic(host(), state.is(dev.ironvault.setup.ModBlocks.ADVANCED_PATTERN_PROVIDER.get()));
    }

    public boolean isAdvanced() {
        return logic.advanced();
    }

    public PatternProviderLogic logic() {
        return logic;
    }

    @Override
    public int energyUpkeep() {
        return 1 + logic.accelerator().upkeep();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        logic.tickRedstone();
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

    /** Sneak-use an FE Card on it to put the card in. */
    @Override
    public dev.ironvault.block.QuickInsertTarget.Result quickInsert(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.player.Player player) {
        if (dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.STACK) && logic.advanced()) {
            return dev.ironvault.block.QuickInsertTarget.insertOne(logic.upgrades(), stack);
        }
        if (dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.ACCELERATOR)) {
            return dev.ironvault.block.QuickInsertTarget.insertOne(logic.accelerator().cards(), stack);
        }
        return dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.ENERGY)
                ? dev.ironvault.block.QuickInsertTarget.insertOne(logic.energy().card(), stack) : dev.ironvault.block.QuickInsertTarget.Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getDisplayName();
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

    /** Broken, it keeps its patterns and cards in its item (see {@link #collectImplicitComponents}); what's coming back from a machine drops. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) return;
        for (ItemStack s : logic.takeReturns()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter components) {
        super.applyImplicitComponents(components);
        if (level != null) dev.ironvault.block.DeviceSettings.apply(components, level.registryAccess(), logic::loadSettings);
        var contents = components.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (contents == null) return;
        for (ItemStack s : logic.loadContents(contents)) {
            if (level != null) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, s);
        }
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (logic.hasContents()) components.set(net.minecraft.core.component.DataComponents.CONTAINER, logic.contents());
        if (level != null) dev.ironvault.block.DeviceSettings.collect(components, level.registryAccess(), logic::saveSettings);
    }

    @Override
    public void removeComponentsFromTag(net.minecraft.world.level.storage.ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("patterns");
        output.discard("upgrades");
        output.discard("energy_card");
    }

    public boolean hasContents() {
        return logic.hasContents();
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
        return new PatternProviderMenu(id, inventory, logic.patterns(), logic.upgrades(), logic.energy().card(), logic.accelerator().cards(), logic, this::stillValid);
    }
}
