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
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * The Autocrafter window: nine pattern slots and the running job on the left, the crafting memory on
 * the right (what it holds, four disk slots below). The memory list is read-only: clicking an entry takes
 * items out, nothing can be put in. The server sends the memory when it changes; a click names an entry
 * of the last list sent.
 *
 * <p>The Advanced Autocrafter's window is wider: five rows of nine pattern slots on the left (one row,
 * plus one per Stack Upgrade, in use), the job above the memory in the middle, and a column of upgrade
 * slots on the right edge: the memory disks (shown as one stack; their real slots are hidden), Stack
 * Upgrades and Speed Upgrades.
 *
 * <p>An Autocrafter working on its own (no network around it) shows its input and output grids instead of the job and
 * the memory: on the regular one, the input in the job's place and the output in the memory's; on the advanced one,
 * the input above the output, in the middle.
 */
public class AutocrafterMenu extends AbstractContainerMenu {
    public static final int WIDTH = 274;
    public static final int HEIGHT = 176;
    public static final int PATTERN_X = 8;
    /** The pattern grid sits a label's height down, with "Patterns" over it, level with the standalone grids. */
    public static final int PATTERN_Y = 28;
    public static final int MEMORY_COLS = 4;
    public static final int MEMORY_ROWS = 5;
    public static final int INVENTORY_Y = 94;

    public static final int ADVANCED_WIDTH = 300;
    public static final int ADVANCED_HEIGHT = 212;
    public static final int ADVANCED_INVENTORY_Y = 130;
    /** The Advanced Autocrafter's column: its memory disks, as one stack (its cards are in the upgrade panel). */
    public static final int COLUMN_X = 276;
    public static final int COLUMN_Y = 18;
    public static final int COLUMN_STEP = 20;

    /**
     * Where things go in one tier's window: the job's status, the memory grid (with its scroll bar right
     * of it) and, on the regular Autocrafter, the row of disk slots under it.
     */
    public record Layout(int width, int height, int statusX, int statusY, int statusW, int memoryX, int memoryLabelY,
                         int memoryY, int diskY, int usageY, int inventoryY) {
        public int scrollX() {
            return memoryX + MEMORY_COLS * 18 + 2;
        }
    }

    public static final Layout REGULAR = new Layout(WIDTH, HEIGHT, 70, 18, 98, 180, 20, 30,
            30 + MEMORY_ROWS * 18 + 7, 30 + MEMORY_ROWS * 18 + 7 + 22, INVENTORY_Y);
    public static final Layout ADVANCED = new Layout(ADVANCED_WIDTH, ADVANCED_HEIGHT, 180, 18, 86, 180, 82, 92,
            -1, 92 + MEMORY_ROWS * 18 + 4, ADVANCED_INVENTORY_Y);

    public static final int BUTTON_CANCEL = 0;
    /** Clicks on the Advanced Autocrafter's memory stack: put the carried disk in, take one out, take one to the inventory. */
    public static final int BUTTON_DISK_PUT = 1;
    public static final int BUTTON_DISK_TAKE = 2;
    public static final int BUTTON_DISK_TO_INVENTORY = 3;
    /** Switch between working for the network's jobs and working on its own. */
    public static final int BUTTON_MODE = 4;
    /** Memory clicks: {@code MEMORY_BUTTONS + entry * 3 + mode}. */
    public static final int MEMORY_BUTTONS = 16;
    public static final int TAKE_STACK = 0;
    public static final int TAKE_HALF = 1;
    public static final int TAKE_TO_INVENTORY = 2;

    public static final int DISK_START = AutocrafterBlockEntity.MAX_PATTERN_SLOTS;
    public static final int UPGRADE_START = DISK_START + AutocrafterBlockEntity.DISK_SLOTS;
    public static final int INPUT_START = UPGRADE_START + AutocrafterBlockEntity.UPGRADE_SLOTS;
    public static final int OUTPUT_START = INPUT_START + StandaloneCrafter.INPUT_SLOTS;
    public static final int KEEP_START = OUTPUT_START + StandaloneCrafter.OUTPUT_SLOTS;
    private static final int PLAYER_START = KEEP_START + StandaloneCrafter.KEEP_SLOTS;
    /** The Keep slots stand in a grid 2 wide right of the output grid (also 2 wide). */
    public static final int KEEP_X = 226;
    /** Reserve input slot {@code i} for the carried item (or what's in it), or clear its reservation: {@code RESERVE_BUTTONS + i}. */
    public static final int RESERVE_BUTTONS = 20_000;
    /** Send pattern slot {@code i}'s result back into the input, or to the output again: {@code LOOP_BUTTONS + i}. */
    public static final int LOOP_BUTTONS = 30_000;
    /** Where the standalone input and output grids sit, in each tier's window. */
    public static final int REGULAR_INPUT_X = 72;
    public static final int REGULAR_OUTPUT_X = 180;
    /** The grids sit a label's height down, with "Input" and "Output" over them. */
    public static final int GRID_Y = 28;
    public static final int ADVANCED_OUTPUT_Y = 104;
    private static final int SYNC_INTERVAL = 10;

    private final boolean advanced;
    private final Layout layout;
    private final Container disks;
    private final Container upgrades;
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

    public AutocrafterMenu(int id, Inventory inventory, Container patterns, Container disks, Container upgrades, Container input,
                           Container output, Container keep, ContainerData data, @Nullable AutocrafterBlockEntity be, boolean advanced) {
        super(ModMenus.AUTOCRAFTER.get(), id);
        this.advanced = advanced;
        this.layout = advanced ? ADVANCED : REGULAR;
        this.disks = disks;
        this.upgrades = upgrades;
        this.data = data;
        this.be = be;
        this.player = inventory.player instanceof ServerPlayer sp ? sp : null;
        for (int i = 0; i < AutocrafterBlockEntity.MAX_PATTERN_SLOTS; i++) {
            // A regular Autocrafter shows its nine slots as a 3x3 grid; the advanced one rows of nine
            int x = advanced ? PATTERN_X + (i % 9) * 18 : PATTERN_X + (i % 3) * 18;
            int y = advanced ? PATTERN_Y + (i / 9) * 18 : PATTERN_Y + (i / 3) * 18;
            addSlot(new Slot(patterns, i, x, y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return getContainerSlot() < unlockedPatterns() && AutocrafterBlockEntity.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public boolean isActive() {
                    return advanced || getContainerSlot() < AutocrafterBlockEntity.PATTERN_SLOTS;
                }
            });
        }
        for (int i = 0; i < AutocrafterBlockEntity.DISK_SLOTS; i++) {
            addSlot(new Slot(disks, i, layout.memoryX() + i * 18, layout.diskY()) {
                @Override
                public boolean isActive() {
                    // The advanced window shows the disks as one stack in its upgrade column instead; working on its
                    // own, the memory isn't used, so empty slots hide
                    return !advanced && !standalone();
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !standalone() && AutocrafterBlockEntity.acceptsDisk(stack, be == null || be.getLevel() == null ? null : be.getLevel().getServer());
                }

                @Override
                public boolean mayPickup(Player player) {
                    return be != null ? be.canRemoveDisk(getContainerSlot()) : !diskLocked(getContainerSlot());
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        // The Advanced Autocrafter's card panel takes Stack and Speed Upgrades; a regular one's, two Speed Upgrades
        for (int i = 0; i < AutocrafterBlockEntity.UPGRADE_SLOTS; i++) {
            boolean used = advanced || i < AutocrafterBlockEntity.REGULAR_UPGRADE_SLOTS;
            java.util.function.Predicate<dev.ironvault.item.UpgradeItem.Type> takes = advanced ? AutocrafterBlockEntity::acceptsUpgrade
                    : type -> type == dev.ironvault.item.UpgradeItem.Type.SPEED;
            addSlot(new dev.ironvault.menu.UpgradeSlot(upgrades, i, dev.ironvault.menu.UpgradePanel.slotX(advanced ? ADVANCED_WIDTH : WIDTH),
                    dev.ironvault.menu.UpgradePanel.slotY(i), takes) {
                @Override
                public boolean isActive() {
                    return used;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return used && super.mayPlace(stack);
                }
            });
        }
        for (int i = 0; i < StandaloneCrafter.INPUT_SLOTS; i++) {
            int x = (advanced ? layout.memoryX() : REGULAR_INPUT_X) + (i % 3) * 18;
            addSlot(new Slot(input, i, x, GRID_Y + (i / 3) * 18) {
                @Override
                public boolean isActive() {
                    return standalone();
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return standalone() && container.canPlaceItem(getContainerSlot(), stack);
                }
            });
        }
        for (int i = 0; i < StandaloneCrafter.OUTPUT_SLOTS; i++) {
            int x = (advanced ? layout.memoryX() : REGULAR_OUTPUT_X) + (i % 2) * 18;
            int y = (advanced ? ADVANCED_OUTPUT_Y : GRID_Y) + (i / 2) * 18;
            addSlot(new Slot(output, i, x, y) {
                @Override
                public boolean isActive() {
                    return standalone();
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        for (int i = 0; i < StandaloneCrafter.KEEP_SLOTS; i++) {
            addSlot(new Slot(keep, i, KEEP_X + (i % 2) * 18, (advanced ? ADVANCED_OUTPUT_Y : GRID_Y) + (i / 2) * 18) {
                @Override
                public boolean isActive() {
                    return standalone();
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return standalone();
                }
            });
        }
        addStandardInventorySlots(inventory, 8, layout.inventoryY());
        addDataSlots(data);
    }

    /** The FE it holds for working on its own. */
    public int standaloneEnergy() {
        return data.get(9) | data.get(10) << 15;
    }

    public int standaloneCapacity() {
        return advanced ? AutocrafterBlockEntity.ADVANCED_STANDALONE_CAPACITY : AutocrafterBlockEntity.STANDALONE_CAPACITY;
    }

    /** Client side: whether a pattern slot's result goes back into the input (working on its own). */
    public boolean loops(int slot) {
        return slot >= 0 && slot < 64 && (clientState.loops() & 1L << slot) != 0;
    }

    /** Client side: the item an input slot is reserved for, or an empty stack. */
    public ItemStack reserved(int slot) {
        List<Resource> reserved = clientState.reserved();
        return slot < reserved.size() && reserved.get(slot) instanceof ItemResource item && !item.isEmpty() ? item.toStack(1) : ItemStack.EMPTY;
    }

    /** Client side: what the Autocrafter made last while working on its own. */
    public ItemStack lastMade() {
        Resource target = clientState.target();
        return standalone() && target instanceof ItemResource item && !item.isEmpty() ? item.toStack(1) : ItemStack.EMPTY;
    }

    /** Whether the Autocrafter works on its own (no network around it): its input and output grids show. */
    public boolean standalone() {
        return (data.get(8) & 1) != 0;
    }

    /** Running or queued jobs, or helping: it can't be switched to work on its own. */
    public boolean busy() {
        return (data.get(8) & 4) != 0;
    }

    /** Working on its own with no FE for a craft and none coming in. */
    public boolean starved() {
        return (data.get(8) & 2) != 0;
    }

    /** Client side: the opener writes whether it is the Advanced Autocrafter. */
    public static AutocrafterMenu client(int id, Inventory inventory, boolean advanced) {
        return new AutocrafterMenu(id, inventory, new SimpleContainer(AutocrafterBlockEntity.MAX_PATTERN_SLOTS),
                new SimpleContainer(AutocrafterBlockEntity.DISK_SLOTS), new SimpleContainer(AutocrafterBlockEntity.UPGRADE_SLOTS),
                new SimpleContainer(StandaloneCrafter.INPUT_SLOTS), new SimpleContainer(StandaloneCrafter.OUTPUT_SLOTS),
                new SimpleContainer(StandaloneCrafter.KEEP_SLOTS), new SimpleContainerData(11), null, advanced);
    }

    public boolean isAdvanced() {
        return advanced;
    }

    /** The Autocrafter this window shows (server side only). */
    public @Nullable AutocrafterBlockEntity blockEntity() {
        return be;
    }

    public Layout layout() {
        return layout;
    }

    /** Pattern slots in use (the rest are locked until more Stack Upgrades go in). */
    public int unlockedPatterns() {
        return AutocrafterBlockEntity.unlockedPatterns(advanced, upgrades);
    }

    public int speedUpgrades() {
        return AutocrafterBlockEntity.speedUpgrades(advanced, upgrades);
    }

    /** The memory disks, in slot order (empty slots left out). */
    public List<ItemStack> memoryDisks() {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < AutocrafterBlockEntity.DISK_SLOTS; i++) {
            if (!disks.getItem(i).isEmpty()) list.add(disks.getItem(i));
        }
        return list;
    }

    /** The disk slot a click on the memory stack takes from: the last disk that can come out, or -1. */
    public int diskToTake() {
        for (int i = AutocrafterBlockEntity.DISK_SLOTS - 1; i >= 0; i--) {
            if (!disks.getItem(i).isEmpty() && (be != null ? be.canRemoveDisk(i) : !diskLocked(i))) return i;
        }
        return -1;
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

    /** Whether this idle Autocrafter is lending its speed to a busy one. */
    public boolean helping() {
        return data.get(7) != 0;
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

    /**
     * A click on an input slot with Reserve on: reserves it for the carried item; with an empty hand, clears its
     * reservation, or reserves it for what's in it.
     */
    private void reserve(StandaloneCrafter crafter, int slot) {
        ItemStack carried = getCarried();
        if (!carried.isEmpty()) crafter.reserve(slot, carried);
        else if (!crafter.reserved(slot).isEmpty()) crafter.clearReservation(slot);
        else crafter.reserve(slot, crafter.input().getItem(slot));
    }

    private static AutocrafterMemoryPayload.State state(AutocrafterBlockEntity be) {
        CraftingMemory memory = be.memory();
        List<ResourceEntry> contents = new ArrayList<>();
        memory.contents().forEach((r, a) -> contents.add(new ResourceEntry(r, a)));
        // A steady order (items, then fluids), so entries don't jump about under the mouse as amounts change
        contents.sort(Comparator.comparing(ResourceEntry::resource, Resources.ORDER));
        CraftingJob job = be.jobs().isEmpty() ? null : be.jobs().iterator().next();
        Resource helpTarget = job == null ? be.helpTarget() : null;
        Resource helpStep = helpTarget == null ? null : be.helpStep();
        // Working on its own, the target is what it made last
        Resource target = job != null ? job.target : helpTarget != null ? helpTarget
                : be.standalone().lastMade().isEmpty() ? ItemResource.EMPTY : ItemResource.of(be.standalone().lastMade());
        return new AutocrafterMemoryPayload.State(target, memory.used(), memory.capacity(),
                memory.types(), memory.maxTypes(), job == null ? 0 : job.memoryItems(), be.lockedDisks(),
                memory.fluidUsed(), memory.fluidCapacity(), memory.fluidTypes(), memory.fluidMaxTypes(),
                job == null ? 0 : job.memoryFluid(), contents, helpStep == null ? ItemResource.EMPTY : helpStep,
                helpTarget == null ? 0 : be.helpAmount(), reservedList(be.standalone()), be.loopPatterns());
    }

    private static List<Resource> reservedList(StandaloneCrafter crafter) {
        List<Resource> list = new ArrayList<>();
        for (int i = 0; i < StandaloneCrafter.INPUT_SLOTS; i++) {
            ItemStack r = crafter.reserved(i);
            list.add(r.isEmpty() ? ItemResource.EMPTY : ItemResource.of(r));
        }
        return list;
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

    public boolean diskLocked(int slot) {
        return (clientState.locked() & (1 << slot)) != 0;
    }

    // ------------------------------------------------------------------ clicks

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_CANCEL) {
            if (be != null) be.cancelCurrent();
            return true;
        }
        if (id == BUTTON_MODE) {
            if (be == null) return !busy() || standalone();
            return be.setStandalone(!be.isStandalone(), player);
        }
        if (id == BUTTON_DISK_PUT || id == BUTTON_DISK_TAKE || id == BUTTON_DISK_TO_INVENTORY) {
            return advanced && be != null && !be.isStandalone() && clickDiskStack(id);
        }
        if (id >= LOOP_BUTTONS && id < LOOP_BUTTONS + AutocrafterBlockEntity.MAX_PATTERN_SLOTS) {
            if (be == null || !be.isStandalone()) return false;
            be.toggleLoop(id - LOOP_BUTTONS);
            syncTimer = 0;
            return true;
        }
        if (id >= RESERVE_BUTTONS && id < RESERVE_BUTTONS + StandaloneCrafter.INPUT_SLOTS) {
            if (be == null || !standalone()) return false;
            reserve(be.standalone(), id - RESERVE_BUTTONS);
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

    /** The memory stack in the upgrade column: the carried disk goes into a free disk slot; otherwise the last disk comes out. */
    private boolean clickDiskStack(int id) {
        ItemStack carried = getCarried();
        if (id == BUTTON_DISK_PUT) {
            for (int i = DISK_START; i < UPGRADE_START && !carried.isEmpty(); i++) {
                Slot slot = slots.get(i);
                if (!slot.hasItem() && slot.mayPlace(carried)) {
                    slot.setByPlayer(carried.split(1));
                    return true;
                }
            }
            return false;
        }
        int disk = diskToTake();
        if (disk < 0) return false;
        Slot slot = slots.get(DISK_START + disk);
        if (id == BUTTON_DISK_TO_INVENTORY) {
            ItemStack stack = slot.getItem().copy();
            if (!moveItemStackTo(stack, PLAYER_START, PLAYER_START + 36, true)) return false;
            slot.set(ItemStack.EMPTY);
            return true;
        }
        if (!carried.isEmpty()) return false;
        setCarried(slot.remove(1));
        slot.setChanged();
        return true;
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
        } else if (standalone()) {
            // Into the input if it takes it, otherwise the Keep slots
            if (!moveItemStackTo(stack, INPUT_START, OUTPUT_START, false)) moveItemStackTo(stack, KEEP_START, PLAYER_START, false);
        } else if (slots.get(DISK_START).mayPlace(stack)) {
            moveItemStackTo(stack, DISK_START, UPGRADE_START, false);
        } else if (stack.getItem() instanceof dev.ironvault.item.UpgradeItem card
                && (advanced ? AutocrafterBlockEntity.acceptsUpgrade(card.type()) : card.type() == dev.ironvault.item.UpgradeItem.Type.SPEED)) {
            dev.ironvault.menu.UpgradeSlot.distribute(stack, slots, UPGRADE_START, PLAYER_START);
            return ItemStack.EMPTY;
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
