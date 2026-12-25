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
 * Nine processing pattern slots, the blocking-mode and redstone-pulse tick boxes, the FE Card slot (with the power
 * priority once a card is in) and the player's inventory.
 */
public class PatternProviderMenu extends AbstractContainerMenu {
    public static final int PATTERN_X = 62;
    public static final int PATTERN_Y = 18;
    public static final int INVENTORY_Y = 116;
    public static final int BUTTON_BLOCKING = 0;
    public static final int BUTTON_PULSE = 1;
    /** Power priority down or up by one, or by ten. */
    public static final int BUTTON_PRIORITY_DOWN = 2;
    public static final int BUTTON_PRIORITY_UP = 3;
    public static final int BUTTON_PRIORITY_DOWN_10 = 4;
    public static final int BUTTON_PRIORITY_UP_10 = 5;
    public static final int WIDTH = 176;
    /** The FE Card slot's index, after the patterns. */
    public static final int CARD_SLOT = PatternProviderLogic.PATTERN_SLOTS;
    public static final int PLAYER_START = CARD_SLOT + 1;

    /** Server side: whether the provider (block or part) is still there and in reach. */
    private final @Nullable Predicate<Player> valid;
    private final @Nullable PatternProviderLogic logic;
    private final ContainerData data;
    private final Container card;

    public PatternProviderMenu(int id, Inventory inventory, Container patterns, Container card, @Nullable PatternProviderLogic logic,
                               @Nullable Predicate<Player> valid) {
        super(ModMenus.PATTERN_PROVIDER.get(), id);
        this.valid = valid;
        this.logic = logic;
        this.card = card;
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
        for (int i = 0; i < PatternProviderLogic.PATTERN_SLOTS; i++) {
            addSlot(new Slot(patterns, i, PATTERN_X + (i % 3) * 18, PATTERN_Y + (i / 3) * 18) {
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
        addSlot(new dev.ironvault.menu.UpgradeSlot(card, 0, dev.ironvault.menu.UpgradePanel.slotX(WIDTH), dev.ironvault.menu.UpgradePanel.slotY(0),
                t -> t == dev.ironvault.item.UpgradeItem.Type.ENERGY));
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    public static PatternProviderMenu client(int id, Inventory inventory) {
        return new PatternProviderMenu(id, inventory, new SimpleContainer(PatternProviderLogic.PATTERN_SLOTS), new SimpleContainer(1), null, null);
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
        int playerStart = PLAYER_START;
        if (slotIndex < playerStart) {
            moveItemStackTo(stack, playerStart, playerStart + 36, true);
        } else if (PatternProviderLogic.accepts(stack)) {
            moveItemStackTo(stack, 0, CARD_SLOT, false);
        } else if (dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.ENERGY)) {
            dev.ironvault.menu.UpgradeSlot.distribute(stack, slots, CARD_SLOT, CARD_SLOT + 1);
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
