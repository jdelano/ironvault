package dev.ironvault.power;

import dev.ironvault.Config;
import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import org.jspecify.annotations.Nullable;

/** Burns any furnace fuel into FE and pushes it into adjacent blocks. */
public class CoalGeneratorBlockEntity extends BlockEntity implements MenuProvider {
    /** Kept below 32,767 so it syncs to the screen through a normal data slot. */
    public static final int CAPACITY = 20_000;
    public static final int MAX_OUTPUT = 200;

    private final SimpleContainer fuel = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return isFuel(stack);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            CoalGeneratorBlockEntity.this.setChanged();
        }
    };
    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, 0, MAX_OUTPUT) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };
    private int burnTime;
    private int burnDuration;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case 0 -> burnTime;
                case 1 -> burnDuration;
                default -> energy.getAmountAsInt();
            };
        }

        @Override
        public void set(int id, int value) {
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public CoalGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COAL_GENERATOR.get(), pos, state);
    }

    public boolean isFuel(ItemStack stack) {
        return level != null && stack.getBurnTime(RecipeType.SMELTING, level.fuelValues()) > 0;
    }

    public SimpleContainer getFuel() {
        return fuel;
    }

    public EnergyHandler getEnergyHandler() {
        return energy;
    }

    public int getEnergy() {
        return energy.getAmountAsInt();
    }

    public void serverTick() {
        if (level == null) return;
        int output = Config.COAL_GENERATOR_OUTPUT.getAsInt();
        boolean wasBurning = burnTime > 0;
        if (burnTime <= 0 && energy.getAmountAsInt() <= CAPACITY - output) {
            ItemStack stack = fuel.getItem(0);
            int duration = stack.isEmpty() ? 0 : stack.getBurnTime(RecipeType.SMELTING, level.fuelValues());
            if (duration > 0) {
                ItemStackTemplate remainder = stack.getCraftingRemainder();
                stack.shrink(1);
                if (stack.isEmpty()) fuel.setItem(0, remainder != null ? remainder.create() : ItemStack.EMPTY);
                fuel.setChanged();
                burnTime = burnDuration = duration;
            }
        }
        if (burnTime > 0) {
            burnTime--;
            energy.set(Math.min(CAPACITY, energy.getAmountAsInt() + output));
            setChanged();
        }
        boolean burning = burnTime > 0;
        if (burning != wasBurning) {
            level.setBlock(worldPosition, getBlockState().setValue(CoalGeneratorBlock.LIT, burning), 3);
        }
        EnergyUtil.pushToNeighbors(level, worldPosition, energy, MAX_OUTPUT);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, fuel.getItems());
        energy.serialize(output);
        output.putInt("burn_time", burnTime);
        output.putInt("burn_duration", burnDuration);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        fuel.getItems().clear();
        ContainerHelper.loadAllItems(input, fuel.getItems());
        energy.deserialize(input);
        burnTime = input.getIntOr("burn_time", 0);
        burnDuration = input.getIntOr("burn_duration", 0);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, fuel);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CoalGeneratorMenu(id, inventory, fuel, data, this);
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }
}
