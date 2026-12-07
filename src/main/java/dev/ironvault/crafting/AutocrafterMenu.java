package dev.ironvault.crafting;

import dev.ironvault.packet.AutocrafterMemoryPayload;
import dev.ironvault.packet.ResourceEntry;
import dev.ironvault.setup.ModMenus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * The Autocrafter window: nine pattern slots and the running job on the left, the crafting memory on
 * the right (what it holds, four disk slots below). The memory list is read-only: clicking an entry takes
 * items out, nothing can be put in. The server sends the memory when it changes; a click names an entry
 * of the last list sent.
 */
public class AutocrafterMenu extends AbstractContainerMenu {
    public static final int WIDTH = 274;
    public static final int HEIGHT = 166;
    public static final int PATTERN_X = 8;
    public static final int PATTERN_Y = 18;
    public static final int MEMORY_X = 180;
    public static final int MEMORY_Y = 30;
    public static final int MEMORY_COLS = 4;
    public static final int MEMORY_ROWS = 5;
    public static final int SCROLL_X = MEMORY_X + MEMORY_COLS * 18 + 2;
    public static final int DISK_X = MEMORY_X;
    public static final int DISK_Y = MEMORY_Y + MEMORY_ROWS * 18 + 7;
    public static final int INVENTORY_Y = 84;

    public static final int BUTTON_CANCEL = 0;
    /** Memory clicks: {@code MEMORY_BUTTONS + entry * 3 + mode}. */
    public static final int MEMORY_BUTTONS = 16;
    public static final int TAKE_STACK = 0;
    public static final int TAKE_HALF = 1;
    public static final int TAKE_TO_INVENTORY = 2;

    private static final int DISK_START = AutocrafterBlockEntity.PATTERN_SLOTS;
    private static final int PLAYER_START = DISK_START + AutocrafterBlockEntity.DISK_SLOTS;
    private static final int SYNC_INTERVAL = 10;

    private final ContainerData data;
    private final @Nullable AutocrafterBlockEntity be;
    private final @Nullable ServerPlayer player;

    // Server side
    private List<ResourceEntry> sentContents = List.of();
    private AutocrafterMemoryPayload.@Nullable State sent;
    private int syncTimer;

    // Client side
    private AutocrafterMemoryPayload.State clientState = AutocrafterMemoryPayload.State.EMPTY;
    private int clientVersion;

    public AutocrafterMenu(int id, Inventory inventory, Container patterns, Container disks, ContainerData data, @Nullable AutocrafterBlockEntity be) {
        super(ModMenus.AUTOCRAFTER.get(), id);
        this.data = data;
        this.be = be;
        this.player = inventory.player instanceof ServerPlayer sp ? sp : null;
        for (int i = 0; i < AutocrafterBlockEntity.PATTERN_SLOTS; i++) {
            addSlot(new Slot(patterns, i, PATTERN_X + (i % 3) * 18, PATTERN_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return AutocrafterBlockEntity.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int i = 0; i < AutocrafterBlockEntity.DISK_SLOTS; i++) {
            int index = i;
            addSlot(new Slot(disks, i, DISK_X + i * 18, DISK_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return AutocrafterBlockEntity.acceptsDisk(stack, be == null || be.getLevel() == null ? null : be.getLevel().getServer());
                }

                @Override
                public boolean mayPickup(Player player) {
                    return be != null ? be.canRemoveDisk(index) : !diskLocked(index);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        addDataSlots(data);
    }

    public static AutocrafterMenu client(int id, Inventory inventory) {
        return new AutocrafterMenu(id, inventory, new SimpleContainer(AutocrafterBlockEntity.PATTERN_SLOTS),
                new SimpleContainer(AutocrafterBlockEntity.DISK_SLOTS), new SimpleContainerData(7), null);
    }

    public boolean hasJob() {
        return data.get(0) >= 0;
    }

    public int amount() {
        return data.get(0);
    }

    public int step() {
        return data.get(1);
    }

    public int stepCount() {
        return data.get(2);
    }

    public int stepDone() {
        return data.get(3);
    }

    public int stepCrafts() {
        return data.get(4);
    }

    public int queueSize() {
        return data.get(5);
    }

    public int status() {
        return data.get(6);
    }

    // ------------------------------------------------------------------ memory sync

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (be == null || --syncTimer > 0) return;
        syncTimer = SYNC_INTERVAL;
        AutocrafterMemoryPayload.State state = state(be);
        if (state.equals(sent)) return;
        sent = state;
        sentContents = state.contents();
        if (player != null) PacketDistributor.sendToPlayer(player, new AutocrafterMemoryPayload(containerId, state));
    }

    private static AutocrafterMemoryPayload.State state(AutocrafterBlockEntity be) {
        CraftingMemory memory = be.memory();
        List<ResourceEntry> contents = new ArrayList<>();
        memory.contents().forEach((r, a) -> contents.add(new ResourceEntry(r, a)));
        // A steady order (items, then fluids), so entries don't jump about under the mouse as amounts change
        contents.sort(Comparator.comparing(ResourceEntry::resource, Resources.ORDER));
        CraftingJob job = be.jobs().isEmpty() ? null : be.jobs().iterator().next();
        return new AutocrafterMemoryPayload.State(job == null ? ItemResource.EMPTY : job.target, memory.used(), memory.capacity(),
                memory.types(), memory.maxTypes(), job == null ? 0 : job.memoryItems(), be.lockedDisks(),
                memory.fluidUsed(), memory.fluidCapacity(), memory.fluidTypes(), memory.fluidMaxTypes(),
                job == null ? 0 : job.memoryFluid(), contents);
    }

    public void setClientState(AutocrafterMemoryPayload.State state) {
        clientState = state;
        clientVersion++;
    }

    public AutocrafterMemoryPayload.State clientState() {
        return clientState;
    }

    public int clientVersion() {
        return clientVersion;
    }

    private boolean diskLocked(int slot) {
        return (clientState.locked() & (1 << slot)) != 0;
    }

    // ------------------------------------------------------------------ clicks

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_CANCEL) {
            if (be != null) be.cancelCurrent();
            return true;
        }
        if (id < MEMORY_BUTTONS || be == null) return false;
        int entry = (id - MEMORY_BUTTONS) / 3;
        int mode = (id - MEMORY_BUTTONS) % 3;
        if (entry >= sentContents.size()) return false;
        // Fluids can't be carried by hand: they go back to storage when the Autocrafter is idle
        if (!(sentContents.get(entry).resource() instanceof ItemResource item)) return false;
        boolean took = take(item, mode, be.memory());
        syncTimer = 0;
        return took;
    }

    /** Takes items out of the memory: a stack (or half of one) onto the cursor, or a stack into the inventory. */
    private boolean take(ItemResource resource, int mode, CraftingMemory memory) {
        int max = resource.getMaxStackSize();
        if (mode == TAKE_TO_INVENTORY) {
            long got = memory.extract(resource, max, false);
            if (got <= 0) return false;
            ItemStack stack = resource.toStack((int) got);
            moveItemStackTo(stack, PLAYER_START, PLAYER_START + 36, true);
            if (!stack.isEmpty()) memory.insert(resource, stack.getCount(), false);
            return stack.getCount() < got;
        }
        ItemStack carried = getCarried();
        if (!carried.isEmpty() && !ItemResource.of(carried).equals(resource)) return false;
        int room = carried.isEmpty() ? max : max - carried.getCount();
        long available = Math.min(max, memory.amount(resource));
        int want = (int) Math.min(room, mode == TAKE_HALF ? (available + 1) / 2 : available);
        if (want <= 0) return false;
        int got = (int) memory.extract(resource, want, false);
        if (got <= 0) return false;
        if (carried.isEmpty()) setCarried(resource.toStack(got));
        else carried.grow(got);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        if (slotIndex < PLAYER_START) {
            if (!slot.mayPickup(player)) return ItemStack.EMPTY;
            moveItemStackTo(stack, PLAYER_START, PLAYER_START + 36, true);
        } else if (AutocrafterBlockEntity.accepts(stack)) {
            moveItemStackTo(stack, 0, DISK_START, false);
        } else if (slots.get(DISK_START).mayPlace(stack)) {
            moveItemStackTo(stack, DISK_START, PLAYER_START, false);
        } else {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return be == null || be.stillValid(player);
    }
}
