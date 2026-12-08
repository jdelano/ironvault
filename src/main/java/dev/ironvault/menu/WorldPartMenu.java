package dev.ironvault.menu;

import dev.ironvault.bus.BlockBreakerPart;
import dev.ironvault.bus.BlockPlacerPart;
import dev.ironvault.bus.TransferPart;
import dev.ironvault.bus.WorldPart;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.setup.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The window of a Block Breaker (a tool slot) or a Block Placer (nine ghost slots listing what to place), with
 * four upgrade slots in a side panel. Slot order: the tool or the list, the upgrades, then the player's inventory.
 */
public class WorldPartMenu extends AbstractContainerMenu {
    public static final int TOOL_X = 8;
    public static final int PATTERN_X = 30;
    public static final int ROW_Y = 30;
    public static final int FILTER_X = 8;
    public static final int STATUS_Y = 52;
    public static final int INVENTORY_Y = 76;
    public static final int UPGRADE_X = TransferMenu.UPGRADE_X;
    public static final int UPGRADE_Y = TransferMenu.UPGRADE_Y;
    public static final int BUTTON_REDSTONE = 0;
    public static final int BUTTON_CLEAR = 1;

    private final @Nullable WorldPart part;
    private final Container items;
    private final ContainerData data;
    private final boolean breaker;
    private final int upgradeStart;
    private final int playerStart;

    public WorldPartMenu(int id, Inventory inventory, @Nullable WorldPart part, Container items, Container upgrades, ContainerData data,
                         boolean breaker) {
        super(ModMenus.WORLD_PART.get(), id);
        this.part = part;
        this.items = items;
        this.data = data;
        this.breaker = breaker;
        if (breaker) {
            addSlot(new Slot(items, BlockBreakerPart.TOOL_SLOT, TOOL_X, ROW_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return BlockBreakerPart.isTool(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
            addSlot(new Slot(items, BlockBreakerPart.PATTERN_SLOT, PATTERN_X, ROW_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return hasAutocraftingCard() && BlockBreakerPart.isToolPattern(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                /** Shown with an Autocrafting Card, or while it still holds a pattern to take out. */
                @Override
                public boolean isActive() {
                    return hasAutocraftingCard() || hasItem();
                }
            });
        } else {
            for (int i = 0; i < BlockPlacerPart.FILTER_SLOTS; i++) {
                addSlot(new Slot(items, i, FILTER_X + i * 18, ROW_Y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }
                });
            }
        }
        upgradeStart = slots.size();
        for (int i = 0; i < UpgradeItem.SLOTS; i++) {
            addSlot(new UpgradeSlot(upgrades, i, UPGRADE_X, UPGRADE_Y + i * 18, breaker ? UpgradeItem.Type::forBreaker : UpgradeItem.Type::forWorld));
        }
        playerStart = slots.size();
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    public static WorldPartMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        boolean breaker = buf.readBoolean();
        return new WorldPartMenu(id, inventory, null, new SimpleContainer(breaker ? 2 : BlockPlacerPart.FILTER_SLOTS),
                new SimpleContainer(UpgradeItem.SLOTS), new SimpleContainerData(2), breaker);
    }

    public boolean isBreaker() {
        return breaker;
    }

    public TransferPart.Redstone redstone() {
        return TransferPart.Redstone.values()[Math.floorMod(data.get(0), TransferPart.Redstone.values().length)];
    }

    public int status() {
        return data.get(1);
    }

    public boolean hasAutocraftingCard() {
        for (int i = upgradeStart; i < playerStart; i++) {
            if (UpgradeItem.is(slots.get(i).getItem(), UpgradeItem.Type.AUTOCRAFTING)) return true;
        }
        return false;
    }

    public int upgradeStart() {
        return upgradeStart;
    }

    public int playerStart() {
        return playerStart;
    }

    public boolean hasRedstoneCard() {
        for (int i = upgradeStart; i < playerStart; i++) {
            if (UpgradeItem.is(slots.get(i).getItem(), UpgradeItem.Type.REDSTONE)) return true;
        }
        return false;
    }

    /** Sets a Block Placer list entry (from a click or a JEI drag). */
    public void setFilter(int slot, ItemStack stack) {
        if (breaker || slot < 0 || slot >= BlockPlacerPart.FILTER_SLOTS) return;
        items.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (!breaker && slotIndex >= 0 && slotIndex < BlockPlacerPart.FILTER_SLOTS) {
            setFilter(slotIndex, getCarried());
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (part == null) return id == BUTTON_REDSTONE || id == BUTTON_CLEAR && !breaker;
        if (id == BUTTON_REDSTONE) {
            part.cycleRedstone();
            return true;
        }
        if (id == BUTTON_CLEAR && !breaker) {
            for (int i = 0; i < items.getContainerSize(); i++) items.setItem(i, ItemStack.EMPTY);
            return true;
        }
        return false;
    }

    /**
     * Shift-click: cards go to the upgrade slots; anything else goes to the tool slot (breaker) or onto the list
     * (placer). From the menu's own slots, back to the inventory.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot clicked = slots.get(slotIndex);
        ItemStack stack = clicked.getItem();
        if (stack.isEmpty() || !breaker && slotIndex < upgradeStart) return ItemStack.EMPTY;
        if (slotIndex < playerStart) {
            ItemStack original = stack.copy();
            if (!moveItemStackTo(stack, playerStart, playerStart + 36, true)) return ItemStack.EMPTY;
            clicked.setChanged();
            return original;
        }
        if (stack.getItem() instanceof UpgradeItem) {
            UpgradeSlot.distribute(stack, slots, upgradeStart, playerStart);
            clicked.setChanged();
            return ItemStack.EMPTY;
        }
        if (breaker) {
            ItemStack original = stack.copy();
            if (!moveItemStackTo(stack, 0, 2, false)) return ItemStack.EMPTY;
            clicked.setChanged();
            return original;
        }
        int free = -1;
        for (int i = 0; i < BlockPlacerPart.FILTER_SLOTS; i++) {
            ItemStack f = items.getItem(i);
            if (ItemStack.isSameItemSameComponents(f, stack)) return ItemStack.EMPTY;
            if (f.isEmpty() && free < 0) free = i;
        }
        if (free >= 0) setFilter(free, stack);
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return part == null || part.stillValid(player);
    }
}
