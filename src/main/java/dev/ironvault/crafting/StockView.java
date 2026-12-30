package dev.ironvault.crafting;

import java.util.Collection;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * A stock map that can also list the stored kinds of one item (its variants: enchanted books, charged tools) without
 * going through every kind: the planner uses this when a network has thousands.
 */
public interface StockView {
    Collection<ItemResource> itemVariants(Item item);
}
