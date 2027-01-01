package dev.ironvault.menu;

import dev.ironvault.bus.BlockBreakerPart;
import dev.ironvault.bus.BlockPlacerPart;
import dev.ironvault.bus.TransferPart;
import dev.ironvault.bus.VacuumPart;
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
 * The window of a Block Breaker (a tool slot), a Block Placer (nine ghost slots listing what to place) or a Vacuum
 * (nine ghost slots listing what to take or leave, a list mode and a range), with four upgrade slots in a side panel.
 * Slot order: the tool or the list, the upgrades, then the player's inventory.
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
    /** The Vacuum's rows: the list mode button above its list, the range line and the status under it. */
    public static final int VACUUM_ROW_Y = 38;
    public static final int VACUUM_RANGE_Y = 60;
    public static final int VACUUM_STATUS_Y = 74;
    public static final int VACUUM_INVENTORY_Y = 98;
    public static final int BUTTON_REDSTONE = 0;
    public static final int BUTTON_CLEAR = 1;
    public static final int BUTTON_MODE = 2;
    public static final int BUTTON_RANGE_DOWN = 3;
    public static final int BUTTON_RANGE_UP = 4;
    public static final int KIND_PLACER = 0;
    public static final int KIND_BREAKER = 1;
    public static final int KIND_VACUUM = 2;
    /** Redstone mode, status, and the Vacuum's range and list mode. */
    public static final int DATA_COUNT = 4;

    private final @Nullable WorldPart part;
    private final Container items;
    private final ContainerData data;
    private final int kind;
    private final boolean breaker;
    private final int upgradeStart;
    private final int playerStart;

    public WorldPartMenu(int id, Inventory inventory, @Nullable WorldPart part, Container items, Container upgrades, ContainerData data,
                         int kind) {
        super(ModMenus.WORLD_PART.get(), id);
        this.part = part;
        this.items = items;
        this.data = data;
        this.kind = kind;
        this.breaker = kind == KIND_BREAKER;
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
                addSlot(new Slot(items, i, FILTER_X + i * 18, rowY()) {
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
        addStandardInventorySlots(inventory, 8, inventoryY());
        addDataSlots(data);
    }

    public static WorldPartMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        int kind = buf.readVarInt();
        return new WorldPartMenu(id, inventory, null, new SimpleContainer(kind == KIND_BREAKER ? 2 : BlockPlacerPart.FILTER_SLOTS),
                new SimpleContainer(UpgradeItem.SLOTS), new SimpleContainerData(DATA_COUNT), kind);
    }

    public int kind() {
        return kind;
    }

    public boolean isBreaker() {
        return breaker;
    }

    public boolean isVacuum() {
        return kind == KIND_VACUUM;
    }

    /** Where the list (or the tool slot) sits. */
    public int rowY() {
        return isVacuum() ? VACUUM_ROW_Y : ROW_Y;
    }

    public int statusY() {
        return isVacuum() ? VACUUM_STATUS_Y : STATUS_Y;
    }

    public int inventoryY() {
        return isVacuum() ? VACUUM_INVENTORY_Y : INVENTORY_Y;
    }

    /** The Vacuum's range, in blocks from the block in front of it. */
    public int range() {
        return data.get(2);
    }

    /** The Vacuum's list mode: only listed items (true) or all but listed. */
    public boolean isWhitelist() {
        return data.get(3) != 0;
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

    /** Sets a Block Placer or Vacuum list entry (from a click or a JEI drag). */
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
        boolean vacuumButton = id == BUTTON_MODE || id == BUTTON_RANGE_DOWN || id == BUTTON_RANGE_UP;
        if (part == null) return id == BUTTON_REDSTONE || id == BUTTON_CLEAR && !breaker || vacuumButton && isVacuum();
        if (id == BUTTON_REDSTONE) {
            part.cycleRedstone();
            return true;
        }
        if (id == BUTTON_CLEAR && !breaker) {
            for (int i = 0; i < items.getContainerSize(); i++) items.setItem(i, ItemStack.EMPTY);
            return true;
        }
        if (part instanceof VacuumPart vacuum) {
            switch (id) {
                case BUTTON_MODE -> vacuum.setWhitelist(!vacuum.isWhitelist());
                case BUTTON_RANGE_DOWN -> vacuum.setRange(vacuum.range() - 1);
                case BUTTON_RANGE_UP -> vacuum.setRange(vacuum.range() + 1);
                default -> {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    /**
     * Shift-click: cards go to the upgrade slots; anything else goes to the tool slot (breaker) or onto the list
     * (placer, vacuum). From the menu's own slots, back to the inventory.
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
