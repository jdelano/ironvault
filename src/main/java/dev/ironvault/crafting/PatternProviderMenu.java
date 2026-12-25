package dev.ironvault.crafting;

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
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * Nine processing pattern slots (36 in an Advanced Pattern Provider, in four rows), the blocking-mode and redstone-pulse tick boxes, the FE Card slot (with the power
 * priority once a card is in) and the player's inventory.
 */
public class PatternProviderMenu extends AbstractContainerMenu {
    public static final int PATTERN_X = 62;
    public static final int PATTERN_Y = 18;
    public static final int INVENTORY_Y = 116;
    /** An Advanced Pattern Provider's window is wider: three rows of twelve, the same height as the regular one. */
    public static final int ADVANCED_X = 8;
    public static final int ADVANCED_COLUMNS = 12;
    public static final int ADVANCED_WIDTH = 2 * ADVANCED_X + ADVANCED_COLUMNS * 18;
    public static final int BUTTON_BLOCKING = 0;
    public static final int BUTTON_PULSE = 1;
    /** Power priority down or up by one, or by ten. */
    public static final int BUTTON_PRIORITY_DOWN = 2;
    public static final int BUTTON_PRIORITY_UP = 3;
    public static final int BUTTON_PRIORITY_DOWN_10 = 4;
    public static final int BUTTON_PRIORITY_UP_10 = 5;
    public static final int WIDTH = 176;


    /** Server side: whether the provider (block or part) is still there and in reach. */
    private final @Nullable Predicate<Player> valid;
    private final @Nullable PatternProviderLogic logic;
    private final ContainerData data;
    private final Container card;
    private final int patternSlots;

    public PatternProviderMenu(int id, Inventory inventory, Container patterns, Container card, @Nullable PatternProviderLogic logic,
                               @Nullable Predicate<Player> valid) {
        super(ModMenus.PATTERN_PROVIDER.get(), id);
        this.valid = valid;
        this.logic = logic;
        this.card = card;
        this.patternSlots = patterns.getContainerSize();
        this.data = logic == null ? new SimpleContainerData(3) : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> logic.blocking() ? 1 : 0;
                    case 1 -> logic.redstonePulse() ? 1 : 0;
                    default -> logic.energy().priority() + dev.ironvault.power.EnergySupply.MAX_PRIORITY; // kept non-negative for syncing
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 3;
            }
        };
        boolean wide = isAdvanced();
        int columns = wide ? ADVANCED_COLUMNS : 3;
        for (int i = 0; i < patternSlots; i++) {
            addSlot(new Slot(patterns, i, (wide ? ADVANCED_X : PATTERN_X) + (i % columns) * 18, PATTERN_Y + (i / columns) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return PatternProviderLogic.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        addSlot(new dev.ironvault.menu.UpgradeSlot(card, 0, dev.ironvault.menu.UpgradePanel.slotX(width()), dev.ironvault.menu.UpgradePanel.slotY(0),
                t -> t == dev.ironvault.item.UpgradeItem.Type.ENERGY));
        addStandardInventorySlots(inventory, (width() - 162) / 2, inventoryY());
        addDataSlots(data);
    }

    public static PatternProviderMenu client(int id, Inventory inventory, int patternSlots) {
        int size = patternSlots == PatternProviderLogic.ADVANCED_PATTERN_SLOTS ? patternSlots : PatternProviderLogic.PATTERN_SLOTS;
        return new PatternProviderMenu(id, inventory, new SimpleContainer(size), new SimpleContainer(1), null, null);
    }

    /** Whether this is an Advanced Pattern Provider's window (36 pattern slots). */
    public boolean isAdvanced() {
        return patternSlots > PatternProviderLogic.PATTERN_SLOTS;
    }

    public int inventoryY() {
        return INVENTORY_Y;
    }

    public int width() {
        return isAdvanced() ? ADVANCED_WIDTH : WIDTH;
    }

    /** The FE Card slot's index, after the patterns. */
    public int cardSlot() {
        return patternSlots;
    }

    /** Whether the FE Card is in, so the provider powers its machines. */
    public boolean hasEnergyCard() {
        return dev.ironvault.item.UpgradeItem.is(card.getItem(0), dev.ironvault.item.UpgradeItem.Type.ENERGY);
    }

    public int priority() {
        return data.get(2) - dev.ironvault.power.EnergySupply.MAX_PRIORITY;
    }

    public boolean blocking() {
        return data.get(0) != 0;
    }

    public boolean redstonePulse() {
        return data.get(1) != 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_BLOCKING) {
            if (logic != null) logic.setBlocking(!logic.blocking());
        } else if (id == BUTTON_PULSE) {
            if (logic != null) logic.setRedstonePulse(!logic.redstonePulse());
        } else if (id >= BUTTON_PRIORITY_DOWN && id <= BUTTON_PRIORITY_UP_10) {
            int delta = switch (id) {
                case BUTTON_PRIORITY_DOWN -> -1;
                case BUTTON_PRIORITY_UP -> 1;
                case BUTTON_PRIORITY_DOWN_10 -> -10;
                default -> 10;
            };
            if (logic != null) logic.energy().setPriority(logic.energy().priority() + delta);
        } else {
            return false;
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        int cardSlot = cardSlot();
        int playerStart = cardSlot + 1;
        if (slotIndex < playerStart) {
            moveItemStackTo(stack, playerStart, playerStart + 36, true);
        } else if (PatternProviderLogic.accepts(stack)) {
            moveItemStackTo(stack, 0, cardSlot, false);
        } else if (dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.ENERGY)) {
            dev.ironvault.menu.UpgradeSlot.distribute(stack, slots, cardSlot, cardSlot + 1);
        } else {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return valid == null || valid.test(player);
    }
}
