package dev.ironvault.crafting;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.UpgradePanel;
import dev.ironvault.menu.UpgradeSlot;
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
 *
 * <p>An Advanced Pattern Provider's window has five rows of nine pattern slots, one open and one more per Stack Upgrade
 * (a row locked again keeps its patterns but doesn't use them), and its upgrade panel holds four Stack Upgrades above the
 * FE Card. The window is wider than the grid so its name fits in the title bar; the grid and the inventory are centred.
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
    /** The Advanced Pattern Provider's window: five rows of nine under a title bar wide enough for its name. */
    public static final int ADVANCED_WIDTH = 220;
    public static final int ADVANCED_INVENTORY_Y = INVENTORY_Y + 2 * 18;

    /** Server side: whether the provider (block or part) is still there and in reach. */
    private final @Nullable Predicate<Player> valid;
    private final @Nullable PatternProviderLogic logic;
    private final ContainerData data;
    private final Container card;
    private final Container accelerators;
    private final Container upgrades;
    private final int patternSlots;

    public PatternProviderMenu(int id, Inventory inventory, Container patterns, Container upgrades, Container card, Container accelerators,
                               @Nullable PatternProviderLogic logic, @Nullable Predicate<Player> valid) {
        super(ModMenus.PATTERN_PROVIDER.get(), id);
        this.valid = valid;
        this.logic = logic;
        this.card = card;
        this.accelerators = accelerators;
        this.upgrades = upgrades;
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
        int columns = wide ? 9 : 3;
        int gridX = wide ? (ADVANCED_WIDTH - 9 * 18) / 2 + 1 : PATTERN_X;
        for (int i = 0; i < patternSlots; i++) {
            addSlot(new Slot(patterns, i, gridX + (i % columns) * 18, PATTERN_Y + (i / columns) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return getContainerSlot() < unlockedPatterns() && PatternProviderLogic.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        // The upgrade panel: Stack Upgrades (advanced only), the Accelerator Cards, then the FE Card with its priority under it
        int w = width();
        int up = upgrades.getContainerSize();
        for (int i = 0; i < up; i++) {
            addSlot(new UpgradeSlot(upgrades, i, UpgradePanel.slotX(w), UpgradePanel.slotY(i), t -> t == UpgradeItem.Type.STACK));
        }
        addSlot(new UpgradeSlot(card, 0, UpgradePanel.slotX(w), UpgradePanel.slotY(up + dev.ironvault.power.Accelerator.SLOTS),
                t -> t == UpgradeItem.Type.ENERGY));
        for (int i = 0; i < dev.ironvault.power.Accelerator.SLOTS; i++) {
            addSlot(new UpgradeSlot(accelerators, i, UpgradePanel.slotX(w), UpgradePanel.slotY(up + i), t -> t == UpgradeItem.Type.ACCELERATOR));
        }
        addStandardInventorySlots(inventory, inventoryX(), inventoryY());
        addDataSlots(data);
    }

    public static PatternProviderMenu client(int id, Inventory inventory, int patternSlots) {
        boolean advanced = patternSlots == PatternProviderLogic.ADVANCED_PATTERN_SLOTS;
        return new PatternProviderMenu(id, inventory, new SimpleContainer(advanced ? patternSlots : PatternProviderLogic.PATTERN_SLOTS),
                new SimpleContainer(advanced ? PatternProviderLogic.STACK_SLOTS : 0), new SimpleContainer(1),
                new SimpleContainer(dev.ironvault.power.Accelerator.SLOTS), null, null);
    }

    /** Whether this is an Advanced Pattern Provider's window (45 pattern slots). */
    public boolean isAdvanced() {
        return patternSlots > PatternProviderLogic.PATTERN_SLOTS;
    }

    public int patternSlots() {
        return patternSlots;
    }

    /** Pattern slots in use (the rest are locked until more Stack Upgrades go in). */
    public int unlockedPatterns() {
        return PatternProviderLogic.unlockedPatterns(patternSlots, upgrades);
    }

    public int width() {
        return isAdvanced() ? ADVANCED_WIDTH : WIDTH;
    }

    public int inventoryX() {
        return (width() - 162) / 2 + 1;
    }

    public int inventoryY() {
        return isAdvanced() ? ADVANCED_INVENTORY_Y : INVENTORY_Y;
    }

    /** Where the pattern grid starts (the tick boxes line up with it). */
    public int gridX() {
        return isAdvanced() ? (ADVANCED_WIDTH - 9 * 18) / 2 + 1 : 8;
    }

    /** Slots in the upgrade panel: the Stack Upgrades, the Accelerator Cards and the FE Card. */
    public int panelSlots() {
        return upgrades.getContainerSize() + dev.ironvault.power.Accelerator.SLOTS + 1;
    }

    /** How many times as fast the machines run with the Accelerator Cards in (1 without). */
    public int speed() {
        return 1 << Math.min(UpgradeItem.count(accelerators, UpgradeItem.Type.ACCELERATOR), dev.ironvault.Config.acceleratorMaxCards());
    }

    private int upgradeStart() {
        return patternSlots;
    }

    /** The FE Card slot's index, after the patterns and the Stack Upgrades. */
    public int cardSlot() {
        return patternSlots + upgrades.getContainerSize();
    }

    /** Whether the FE Card is in, so the provider powers its machines. */
    public boolean hasEnergyCard() {
        return UpgradeItem.is(card.getItem(0), UpgradeItem.Type.ENERGY);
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
        int playerStart = cardSlot + 1 + dev.ironvault.power.Accelerator.SLOTS;
        if (slotIndex < playerStart) {
            moveItemStackTo(stack, playerStart, playerStart + 36, true);
        } else if (PatternProviderLogic.accepts(stack)) {
            moveItemStackTo(stack, 0, unlockedPatterns(), false);
        } else if (UpgradeItem.is(stack, UpgradeItem.Type.STACK) && upgrades.getContainerSize() > 0) {
            UpgradeSlot.distribute(stack, slots, upgradeStart(), cardSlot);
        } else if (UpgradeItem.is(stack, UpgradeItem.Type.ENERGY)) {
            UpgradeSlot.distribute(stack, slots, cardSlot, cardSlot + 1);
        } else if (UpgradeItem.is(stack, UpgradeItem.Type.ACCELERATOR)) {
            UpgradeSlot.distribute(stack, slots, cardSlot + 1, playerStart);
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
