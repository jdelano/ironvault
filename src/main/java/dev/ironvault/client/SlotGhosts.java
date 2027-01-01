package dev.ironvault.client;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.UpgradeSlot;
import dev.ironvault.setup.ModItems;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Faded pictures in empty upgrade slots of what can go there. Each device's empty slots show the cards it takes,
 * ones it doesn't have yet first, so a glance shows every kind of card it can use.
 */
public final class SlotGhosts {
    private SlotGhosts() {
    }

    public static Item item(UpgradeItem.Type type) {
        return switch (type) {
            case RANGE -> ModItems.RANGE_UPGRADE.get();
            case DIMENSIONAL -> ModItems.DIMENSIONAL_UPGRADE.get();
            case SPEED -> ModItems.SPEED_UPGRADE.get();
            case STACK -> ModItems.STACK_UPGRADE.get();
            case LINK -> ModItems.LINK_UPGRADE.get();
            case REDSTONE -> ModItems.REDSTONE_CARD.get();
            case MAGNET -> ModItems.MAGNET_CARD.get();
            case RESTOCK -> ModItems.RESTOCK_CARD.get();
            case AUTO_STOCK -> ModItems.AUTO_STOCK_CARD.get();
            case PICK_BLOCK -> ModItems.PICK_BLOCK_CARD.get();
            case UNIVERSAL -> ModItems.UNIVERSAL_CARD.get();
            case CHARGING -> ModItems.CHARGING_CARD.get();
            case AUTOCRAFTING -> ModItems.AUTOCRAFTING_CARD.get();
            case ENERGY -> ModItems.ENERGY_CARD.get();
            case ACCELERATOR -> ModItems.ACCELERATOR_CARD.get();
        };
    }

    /** The card to show faded in each empty, shown upgrade slot of {@code menu}. */
    public static Map<Slot, ItemStack> upgrades(AbstractContainerMenu menu) {
        Map<Container, List<UpgradeSlot>> groups = new LinkedHashMap<>();
        for (Slot slot : menu.slots) {
            if (slot instanceof UpgradeSlot u && u.isActive()) groups.computeIfAbsent(u.container, c -> new ArrayList<>()).add(u);
        }
        Map<Slot, ItemStack> ghosts = new IdentityHashMap<>();
        for (List<UpgradeSlot> group : groups.values()) {
            List<UpgradeItem.Type> order = suggestions(group);
            for (UpgradeSlot slot : group) {
                if (slot.hasItem()) continue;
                // The first suggestion this slot takes; it then goes to the back, so the next slot shows another
                for (int i = 0; i < order.size(); i++) {
                    UpgradeItem.Type type = order.get(i);
                    if (!slot.accepts(type)) continue;
                    ghosts.put(slot, new ItemStack(item(type)));
                    order.add(order.remove(i));
                    break;
                }
            }
        }
        return ghosts;
    }

    /** The cards a device's upgrade slots still take: ones it has none of first, then ones it can have more of. */
    private static List<UpgradeItem.Type> suggestions(List<UpgradeSlot> group) {
        List<UpgradeItem.Type> missing = new ArrayList<>();
        List<UpgradeItem.Type> more = new ArrayList<>();
        for (UpgradeItem.Type type : UpgradeItem.Type.values()) {
            boolean taken = false;
            for (UpgradeSlot slot : group) taken |= slot.accepts(type);
            if (!taken) continue;
            int have = 0;
            for (UpgradeSlot slot : group) if (UpgradeItem.is(slot.getItem(), type)) have += slot.getItem().getCount();
            if (have == 0) missing.add(type);
            else if (have < type.maxPerDevice()) more.add(type);
        }
        missing.addAll(more);
        return missing;
    }

    /** "Takes: …" for an empty upgrade slot, naming every card it accepts. */
    public static Component takes(UpgradeSlot slot) {
        List<Component> names = new ArrayList<>();
        for (UpgradeItem.Type type : UpgradeItem.Type.values()) {
            if (slot.accepts(type)) names.add(item(type).getName(new ItemStack(item(type))));
        }
        return Component.translatable("gui.ironvault.upgrade_slot.takes", ComponentUtils.formatList(names, Component.literal(", ")));
    }
}
