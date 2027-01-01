package dev.ironvault.client;

import dev.ironvault.bus.BlockPlacerPart;
import dev.ironvault.bus.StorageBusPart;
import dev.ironvault.bus.TransferPart;
import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.crafting.JobRequesterMenu;
import dev.ironvault.iface.InterfaceMenu;
import dev.ironvault.menu.DiskDriveMenu;
import dev.ironvault.menu.LevelEmitterMenu;
import dev.ironvault.menu.PatternTerminalMenu;
import dev.ironvault.menu.StorageBusMenu;
import dev.ironvault.menu.TransferMenu;
import dev.ironvault.menu.WorldPartMenu;
import dev.ironvault.packet.SetFilterPayload;
import dev.ironvault.storage.StorageFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Where an item or fluid dragged out of a recipe viewer (JEI or REI) can be dropped on an Ironvault screen,
 * and what dropping it does: it sets a filter or target slot to that item without using one up.
 */
public final class GhostTargets {
    /** A slot on screen and what happens when the dragged ingredient is dropped there. */
    public record Target(Rect2i area, Runnable accept) {
    }

    private GhostTargets() {
    }

    /**
     * The drop targets for an item or fluid on this screen; empty if the screen takes neither.
     *
     * @param item  the dragged item, or empty
     * @param fluid the dragged fluid, used when there is no item (it starts at one bucket)
     */
    public static List<Target> of(Screen screen, ItemStack item, FluidStack fluid) {
        ItemStack one = item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
        ItemStack fluidMarker = one.isEmpty() && !fluid.isEmpty()
                ? GhostFluid.stack(FluidResource.of(fluid), FluidType.BUCKET_VOLUME) : ItemStack.EMPTY;
        ItemStack either = one.isEmpty() ? fluidMarker : one;
        return switch (screen) {
            case TransferScreen s -> {
                TransferMenu menu = s.getMenu();
                yield row(s, one, TransferPart.FILTER_SLOTS, TransferMenu.FILTER_X, TransferMenu.FILTER_Y, menu.containerId, menu::setFilter);
            }
            case StorageBusScreen s -> {
                StorageBusMenu menu = s.getMenu();
                yield row(s, one, StorageBusPart.FILTER_SLOTS, StorageBusMenu.FILTER_X, StorageBusMenu.FILTER_Y, menu.containerId, menu::setFilter);
            }
            case DiskDriveScreen s -> {
                DiskDriveMenu menu = s.getMenu();
                if (!menu.showsSettings()) yield List.of();
                yield row(s, either, StorageFilter.SLOTS, DiskDriveMenu.FILTER_X, DiskDriveMenu.FILTER_Y, menu.containerId, menu::setFilter);
            }
            case DiskWorkbenchScreen s -> {
                dev.ironvault.workbench.DiskWorkbenchMenu menu = s.getMenu();
                if (!menu.editable()) yield List.of();
                int first = dev.ironvault.workbench.DiskWorkbenchMenu.FIRST_FILTER_SLOT;
                yield slots(s, either, first, first + dev.ironvault.storage.DiskFilter.SLOTS, i -> true, (i, v) -> {
                    menu.setFilter(i - first, v);
                    ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, i - first, v));
                });
            }
            case WorldPartScreen s -> {
                WorldPartMenu menu = s.getMenu();
                if (menu.isBreaker() || !menu.isVacuum() && !BlockPlacerPart.placeable(one)) yield List.of();
                yield row(s, one, BlockPlacerPart.FILTER_SLOTS, WorldPartMenu.FILTER_X, menu.rowY(), menu.containerId, menu::setFilter);
            }
            case AutoStockScreen s -> {
                dev.ironvault.menu.AutoStockMenu menu = s.getMenu();
                if (one.isEmpty()) yield List.of();
                List<Target> targets = new ArrayList<>();
                for (int i = 0; i < dev.ironvault.item.AutoStockList.SIZE; i++) {
                    int entry = i;
                    Rect2i area = new Rect2i(s.getGuiLeft() + dev.ironvault.menu.AutoStockMenu.GRID_X + (i % dev.ironvault.menu.AutoStockMenu.COLUMNS) * 18,
                            s.getGuiTop() + dev.ironvault.menu.AutoStockMenu.GRID_Y + (i / dev.ironvault.menu.AutoStockMenu.COLUMNS) * 18, 16, 16);
                    targets.add(new Target(area, () -> ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, entry, one.copy()))));
                }
                yield targets;
            }
            case LevelEmitterScreen s -> {
                LevelEmitterMenu menu = s.getMenu();
                if (either.isEmpty()) yield List.of();
                Rect2i area = new Rect2i(s.getGuiLeft() + LevelEmitterMenu.SLOT_X, s.getGuiTop() + LevelEmitterMenu.SLOT_Y, 16, 16);
                yield List.of(new Target(area, () -> {
                    menu.setWatched(either);
                    ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, 0, either));
                }));
            }
            case JobRequesterScreen s -> {
                JobRequesterMenu menu = s.getMenu();
                yield slots(s, either, 0, menu.unlockedJobs(), i -> true, (i, v) -> {
                    menu.setTarget(i, v);
                    ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, i, v));
                });
            }
            case InterfaceScreen s -> {
                InterfaceMenu menu = s.getMenu();
                yield slots(s, either, 0, menu.unlockedEntries(), i -> true, (i, v) -> {
                    menu.setTarget(i, v);
                    ClientPacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, i, v));
                });
            }
            case PatternTerminalScreen s -> {
                PatternTerminalMenu menu = s.getMenu();
                // Fluids only go into a processing pattern
                ItemStack value = menu.isProcessing() ? either : one;
                yield slots(s, value, PatternTerminalMenu.INPUT_START, PatternTerminalMenu.BLANK_SLOT, menu::isEditableGhost,
                        (i, v) -> s.setGhost(i, v));
            }
            default -> List.of();
        };
    }

    /** A row of filter slots that tells the server with {@link SetFilterPayload}. */
    private static List<Target> row(IronvaultScreen<?> screen, ItemStack value, int count, int x, int y, int containerId,
                                    BiConsumer<Integer, ItemStack> setLocally) {
        if (value.isEmpty()) return List.of();
        List<Target> targets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int slot = i;
            Rect2i area = new Rect2i(screen.getGuiLeft() + x + i * 18, screen.getGuiTop() + y, 16, 16);
            targets.add(new Target(area, () -> {
                setLocally.accept(slot, value.copy());
                ClientPacketDistributor.sendToServer(new SetFilterPayload(containerId, slot, value.copy()));
            }));
        }
        return targets;
    }

    /** The menu slots from {@code from} up to {@code to} (exclusive) that pass {@code usable}. */
    private static List<Target> slots(IronvaultScreen<?> screen, ItemStack value, int from, int to,
                                      java.util.function.IntPredicate usable, BiConsumer<Integer, ItemStack> accept) {
        if (value.isEmpty()) return List.of();
        List<Target> targets = new ArrayList<>();
        for (int i = from; i < to; i++) {
            if (!usable.test(i)) continue;
            Slot slot = screen.getMenu().getSlot(i);
            int index = i;
            Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
            targets.add(new Target(area, () -> accept.accept(index, value.copy())));
        }
        return targets;
    }
}
