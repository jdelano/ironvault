package dev.ironvault.power;

import dev.ironvault.setup.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import org.jspecify.annotations.Nullable;

public class CoalGeneratorMenu extends AbstractContainerMenu {
    public static final int FUEL_X = 80;
    public static final int FUEL_Y = 53;

    private final ContainerData data;
    private final @Nullable CoalGeneratorBlockEntity be;
    private final Player player;

    public CoalGeneratorMenu(int id, Inventory inventory, Container fuel, ContainerData data, @Nullable CoalGeneratorBlockEntity be) {
        super(ModMenus.COAL_GENERATOR.get(), id);
        this.data = data;
        this.be = be;
        this.player = inventory.player;
        addSlot(new Slot(fuel, 0, FUEL_X, FUEL_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isFuel(stack);
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    public static CoalGeneratorMenu client(int id, Inventory inventory) {
        return new CoalGeneratorMenu(id, inventory, new SimpleContainer(1), new SimpleContainerData(3), null);
    }

    private boolean isFuel(ItemStack stack) {
        return stack.getBurnTime(RecipeType.SMELTING, player.level().fuelValues()) > 0;
    }

    public int burnTime() {
        return data.get(0);
    }

    public int burnDuration() {
        return data.get(1);
    }

    public int energy() {
        return data.get(2);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (slotIndex == 0) {
            if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY;
        } else if (!isFuel(stack) || !moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return be == null || be.stillValid(player);
    }
}
