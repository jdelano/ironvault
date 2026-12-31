package dev.ironvault.menu;

import dev.ironvault.bus.LevelEmitterPart;
import dev.ironvault.crafting.GhostFluid;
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

/** Level Emitter settings: what it watches (a ghost slot), the threshold, and whether it is on above or below it. */
public class LevelEmitterMenu extends AbstractContainerMenu implements TextMenu {
    public static final int SLOT_X = 8;
    public static final int SLOT_Y = 20;
    /** The next mode, and the one before. */
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_MODE_BACK = 1;
    public static final int INVENTORY_Y = 122;
    /** The text fields: the amount, and (latched) the amount it goes off at. */
    public static final int FIELD_THRESHOLD = 0;
    public static final int FIELD_UNTIL = 1;

    private final Container filter;
    private final ContainerData data;
    private final @Nullable LevelEmitterPart part;
    private final long threshold;
    private final long until;

    public LevelEmitterMenu(int id, Inventory inventory, Container filter, ContainerData data, @Nullable LevelEmitterPart part, long threshold,
                            long until) {
        super(ModMenus.LEVEL_EMITTER.get(), id);
        this.filter = filter;
        this.data = data;
        this.part = part;
        this.threshold = threshold;
        this.until = until;
        addSlot(new Slot(filter, 0, SLOT_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    public static LevelEmitterMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new LevelEmitterMenu(id, inventory, new SimpleContainer(1), new SimpleContainerData(6), null, buf.readVarLong(), buf.readVarLong());
    }

    /** The threshold when the window opened (the field shows it from then on). */
    public long threshold() {
        return threshold;
    }

    /** Latched: the amount it goes off at, when the window opened. */
    public long until() {
        return until;
    }

    public int mode() {
        return data.get(0);
    }

    public boolean lit() {
        return data.get(1) != 0;
    }

    public int status() {
        return data.get(2);
    }

    public long stored() {
        return (long) data.get(3) | (long) data.get(4) << 15 | (long) data.get(5) << 30;
    }

    public ItemStack watched() {
        return filter.getItem(0);
    }

    public void setWatched(ItemStack stack) {
        filter.setItem(0, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    /** Left-click with a filled container watches its fluid, right-click the item itself; an empty hand clears. */
    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex == 0) {
            if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) {
                setWatched(GhostFluid.ghostFrom(getCarried(), buttonNum == 0));
            }
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_MODE && id != BUTTON_MODE_BACK) return false;
        data.set(0, Math.floorMod(mode() + (id == BUTTON_MODE ? 1 : -1), LevelEmitterPart.MODES));
        return true;
    }

    @Override
    public void setText(Player player, int field, String value) {
        if (part == null || field != FIELD_THRESHOLD && field != FIELD_UNTIL) return;
        long n;
        try {
            n = value.isBlank() ? 0 : Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            n = LevelEmitterPart.MAX_THRESHOLD;
        }
        if (field == FIELD_UNTIL) part.setUntil(n);
        else part.setThreshold(n);
    }

    /** Shift-clicking an inventory item watches it (its fluid, for a filled bucket). */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex == 0) return ItemStack.EMPTY;
        ItemStack stack = slots.get(slotIndex).getItem();
        if (!stack.isEmpty()) setWatched(GhostFluid.ghostFrom(stack, true));
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return part == null || part.stillValid(player);
    }
}
