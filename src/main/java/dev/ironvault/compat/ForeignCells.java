package dev.ironvault.compat;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.compat.ae2.Ae2Cells;
import dev.ironvault.storage.MountedCell;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

/**
 * Storage cells from other mods that work in a Disk Drive: Applied Energistics 2's, and any other mod's cells built on
 * its cell API (such as infinite cells). Nothing here touches AE2's classes unless AE2 is installed.
 */
public final class ForeignCells {
    private static @Nullable Boolean ae2;
    /** What the drive's window and Jade show for a cell, worked out once per stack the client receives. */
    private static final Map<ItemStack, Info> INFO = new WeakHashMap<>();

    private ForeignCells() {
    }

    /**
     * A cell as the drive's window shows it: how full it is, its size in items where it has one (0 for a cell with no
     * fixed size, which then counts towards no total), what of that is used, and lines for its tooltip.
     */
    public record Info(double fill, long capacity, long used, List<Component> lines) {
        public static final Info NONE = new Info(0, 0, 0, List.of());
    }

    public static boolean ae2() {
        if (ae2 == null) {
            ModList list = ModList.get();
            ae2 = list != null && list.isLoaded("ae2");
        }
        return ae2;
    }

    /** Whether the stack is another mod's storage cell that a Disk Drive takes. */
    public static boolean isCell(ItemStack stack) {
        return !stack.isEmpty() && ae2() && Ae2Cells.isCell(stack);
    }

    /** The cell's storage for a drive slot, or null if it isn't a cell. {@code onChange} runs when its contents change. */
    public static @Nullable MountedCell mount(ItemStack stack, Runnable onChange) {
        return isCell(stack) ? Ae2Cells.mount(stack, onChange) : null;
    }

    /** Sneak-use a cell on a Disk Drive to put it in, as with a disk. */
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isSecondaryUseActive() || !isCell(event.getItemStack())) return;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof DiskDriveBlockEntity)) return;
        InteractionResult result = QuickInsertTarget.use(new UseOnContext(event.getEntity(), event.getHand(), event.getHitVec()));
        if (result == null) return;
        event.setCancellationResult(result);
        event.setCanceled(true);
    }

    /** Whether a Disk Workbench can edit the cell's partition list (AE2's own cells). */
    public static boolean canPartition(ItemStack stack) {
        return isCell(stack) && Ae2Cells.canPartition(stack);
    }

    /** The cell's partition list as ghost stacks, one per slot (empty where nothing is listed). */
    public static List<ItemStack> partition(ItemStack stack) {
        return canPartition(stack) ? Ae2Cells.partition(stack) : List.of();
    }

    public static void setPartition(ItemStack stack, int slot, ItemStack ghost) {
        if (canPartition(stack)) Ae2Cells.setPartition(stack, slot, ghost);
    }

    /** What the drive's window shows for a cell (read from the item, so it works on the client). */
    public static Info info(ItemStack stack) {
        if (!isCell(stack)) return Info.NONE;
        synchronized (INFO) {
            return INFO.computeIfAbsent(stack, Ae2Cells::info);
        }
    }
}
