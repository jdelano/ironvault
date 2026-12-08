package dev.ironvault.storage;

import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.ItemStorage;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Another mod's storage cell sitting in a Disk Drive slot (see {@link dev.ironvault.compat.ForeignCells}). The drive
 * keeps one per slot while the cell stays in it, so every change goes through the same cell inventory, and writes the
 * changes back to the cell item with {@link #flush} before the item leaves the slot or the drive is saved.
 */
public interface MountedCell {
    /** The cell item this was mounted from; a different stack in the slot means a different cell. */
    ItemStack stack();

    /** Offers the network a view of the cell's items and one of its fluids, as far as the cell holds each. */
    void provide(Consumer<ItemStorage> items, Consumer<FluidStorage> fluids, Predicate<ItemResource> acceptsItem,
            Predicate<FluidResource> acceptsFluid, int priority);

    /** Writes unsaved changes to the cell item. @return whether anything was written. */
    boolean flush();

    /** How full the cell is, 0 to 1 (by bytes or types, whichever is fuller, where the cell says). */
    double fill();
}
