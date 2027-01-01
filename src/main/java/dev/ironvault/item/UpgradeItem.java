package dev.ironvault.item;

import dev.ironvault.block.QuickInsertTarget;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * An upgrade card. Wireless terminals and Antennas take Range and Dimensional cards; wireless terminals also take the
 * Magnet, Restock, Pick Block and Universal expansion cards; Wireless Hubs take Range and Link cards; Pattern Providers
 * and Interfaces take an FE Card;
 * Importers/Exporters take Speed, Stack and Redstone cards; Block Breakers and Placers take Speed and Redstone cards,
 * and Block Breakers an Autocrafting Card too; Advanced Interfaces take Stack Upgrades and an Autocrafting Card.
 */
public class UpgradeItem extends Item {
    public enum Type {
        RANGE, DIMENSIONAL, SPEED, STACK, LINK, REDSTONE,
        /** Wireless terminal expansion cards. */
        MAGNET, RESTOCK, PICK_BLOCK, UNIVERSAL, CHARGING, AUTO_STOCK,
        /** Lets a Block Breaker craft its own tools, and an Advanced Interface craft what it stocks. */
        AUTOCRAFTING,
        /** Lets a Pattern Provider or Interface power the machines it's attached to from the network's FE disks. */
        ENERGY,
        /** Makes the machines a Pattern Provider or Interface is attached to run faster (see Accelerator). */
        ACCELERATOR;

        /** Wireless range cards: Wireless Antennas and wireless terminals take them. */
        public boolean forWireless() {
            return this == RANGE || this == DIMENSIONAL;
        }

        /** Wireless terminals take the range cards and the expansion cards. */
        public boolean forTerminal() {
            return forWireless() || this == MAGNET || this == RESTOCK || this == PICK_BLOCK || this == UNIVERSAL || this == CHARGING
                    || this == AUTO_STOCK;
        }

        /** Importers and Exporters take Speed, Stack and Redstone cards. */
        public boolean forTransfer() {
            return this == SPEED || this == STACK || this == REDSTONE;
        }

        /** Block Placers take Speed and Redstone cards. */
        public boolean forWorld() {
            return this == SPEED || this == REDSTONE;
        }

        /** Block Breakers also take an Autocrafting Card. */
        public boolean forBreaker() {
            return forWorld() || this == AUTOCRAFTING;
        }

        /** Advanced Interfaces take Stack Upgrades and an Autocrafting Card. */
        public boolean forInterface() {
            return this == STACK || this == AUTOCRAFTING;
        }

        /** How many of this card one device can use: one Redstone, Autocrafting or FE Card, otherwise every slot. */
        public int maxPerDevice() {
            return this == REDSTONE || this == AUTOCRAFTING || this == ENERGY ? 1 : Integer.MAX_VALUE;
        }

        /** Wireless Hubs take Range Upgrades (further reach) and Link Upgrades (more clients). */
        public boolean forHub() {
            return this == RANGE || this == LINK;
        }
    }

    public static final int SLOTS = 4;

    private final Type type;

    public UpgradeItem(Properties properties, Type type) {
        super(properties);
        this.type = type;
    }

    public Type type() {
        return type;
    }

    public static boolean is(ItemStack stack, Type type) {
        return stack.getItem() instanceof UpgradeItem u && u.type == type;
    }

    /** Sneak-use on a device that takes this card (or on an Importer/Exporter on a cable) to install it. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        InteractionResult result = QuickInsertTarget.use(context);
        return result != null ? result : InteractionResult.PASS;
    }

    /** Whether {@code container} has room for another card of {@code type} in {@code slot} (see {@link Type#maxPerDevice()}). */
    public static boolean roomFor(Container container, int slot, Type type) {
        return roomFor(container, slot, type, type.maxPerDevice());
    }

    /** Whether {@code slot} may take one more card of {@code type} when the device uses at most {@code max} of them. */
    public static boolean roomFor(Container container, int slot, Type type, int max) {
        if (max == Integer.MAX_VALUE) return true;
        int others = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (i != slot && is(container.getItem(i), type)) others++;
        }
        return others < max;
    }

    public static int count(Container upgrades, Type type) {
        int n = 0;
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            if (is(upgrades.getItem(i), type)) n += upgrades.getItem(i).getCount();
        }
        return n;
    }

    /**
     * Splits stacks of cards into one card per slot, in order (saves from before every device held one card per slot
     * kept up to four in one). Cards that don't fit any more are left where they were.
     */
    public static void spread(Container upgrades) {
        java.util.List<ItemStack> cards = new java.util.ArrayList<>();
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            ItemStack stack = upgrades.getItem(i);
            if (stack.getCount() <= 1) continue;
            for (int n = 1; n < stack.getCount(); n++) cards.add(stack.copyWithCount(1));
            stack.setCount(1);
        }
        for (int i = 0; i < upgrades.getContainerSize() && !cards.isEmpty(); i++) {
            if (upgrades.getItem(i).isEmpty()) upgrades.setItem(i, cards.removeFirst());
        }
        if (!cards.isEmpty()) {
            // No room: put the rest back on the first card of their kind rather than lose them
            for (ItemStack card : cards) {
                for (int i = 0; i < upgrades.getContainerSize(); i++) {
                    if (ItemStack.isSameItemSameComponents(upgrades.getItem(i), card)) {
                        upgrades.getItem(i).grow(1);
                        break;
                    }
                }
            }
        }
    }
}
