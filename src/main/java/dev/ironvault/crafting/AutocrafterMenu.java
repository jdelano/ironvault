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
 */
public class AutocrafterMenu extends AbstractContainerMenu {
    public static final int WIDTH = 274;
    public static final int HEIGHT = 166;
    public static final int PATTERN_X = 8;
    public static final int PATTERN_Y = 18;
    public static final int MEMORY_COLS = 4;
    public static final int MEMORY_ROWS = 5;
    public static final int INVENTORY_Y = 84;

    public static final int ADVANCED_WIDTH = 300;
    public static final int ADVANCED_HEIGHT = 202;
    public static final int ADVANCED_INVENTORY_Y = 120;
    /** The Advanced Autocrafter's upgrade column: memory disks, Stack Upgrades, Speed Upgrades. */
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
    /** Memory clicks: {@code MEMORY_BUTTONS + entry * 3 + mode}. */
    public static final int MEMORY_BUTTONS = 16;
    public static final int TAKE_STACK = 0;
    public static final int TAKE_HALF = 1;
    public static final int TAKE_TO_INVENTORY = 2;

    public static final int DISK_START = AutocrafterBlockEntity.MAX_PATTERN_SLOTS;
    public static final int UPGRADE_START = DISK_START + AutocrafterBlockEntity.DISK_SLOTS;
    private static final int PLAYER_START = UPGRADE_START + AutocrafterBlockEntity.UPGRADE_SLOTS;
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

    public AutocrafterMenu(int id, Inventory inventory, Container patterns, Container disks, Container upgrades, ContainerData data,
                           @Nullable AutocrafterBlockEntity be, boolean advanced) {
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
                    // The advanced window shows the disks as one stack in its upgrade column instead
                    return !advanced;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return AutocrafterBlockEntity.acceptsDisk(stack, be == null || be.getLevel() == null ? null : be.getLevel().getServer());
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
        for (int i = 0; i < AutocrafterBlockEntity.UPGRADE_SLOTS; i++) {
            addSlot(new Slot(upgrades, i, COLUMN_X, COLUMN_Y + (i + 1) * COLUMN_STEP) {
                @Override
                public boolean isActive() {
                    return advanced;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return advanced && AutocrafterBlockEntity.acceptsUpgrade(getContainerSlot(), stack);
                }

                @Override
                public int getMaxStackSize() {
                    return AutocrafterBlockEntity.MAX_UPGRADES;
                }
            });
        }
        addStandardInventorySlots(inventory, 8, layout.inventoryY());
        addDataSlots(data);
    }

    /** Client side: the opener writes whether it is the Advanced Autocrafter. */
    public static AutocrafterMenu client(int id, Inventory inventory, boolean advanced) {
        return new AutocrafterMenu(id, inventory, new SimpleContainer(AutocrafterBlockEntity.MAX_PATTERN_SLOTS),
                new SimpleContainer(AutocrafterBlockEntity.DISK_SLOTS), new SimpleContainer(AutocrafterBlockEntity.UPGRADE_SLOTS),
                new SimpleContainerData(8), null, advanced);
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
        return AutocrafterBlockEntity.unlockedPatterns(advanced, upgrades.getItem(AutocrafterBlockEntity.UPGRADE_STACK));
    }

    public int speedUpgrades() {
        return advanced ? AutocrafterBlockEntity.upgradeCount(upgrades.getItem(AutocrafterBlockEntity.UPGRADE_SPEED),
                AutocrafterBlockEntity.UPGRADE_SPEED) : 0;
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

    private static AutocrafterMemoryPayload.State state(AutocrafterBlockEntity be) {
        CraftingMemory memory = be.memory();
        List<ResourceEntry> contents = new ArrayList<>();
        memory.contents().forEach((r, a) -> contents.add(new ResourceEntry(r, a)));
        // A steady order (items, then fluids), so entries don't jump about under the mouse as amounts change
        contents.sort(Comparator.comparing(ResourceEntry::resource, Resources.ORDER));
        CraftingJob job = be.jobs().isEmpty() ? null : be.jobs().iterator().next();
        Resource helpTarget = job == null ? be.helpTarget() : null;
        Resource helpStep = helpTarget == null ? null : be.helpStep();
        Resource target = job != null ? job.target : helpTarget != null ? helpTarget : ItemResource.EMPTY;
        return new AutocrafterMemoryPayload.State(target, memory.used(), memory.capacity(),
                memory.types(), memory.maxTypes(), job == null ? 0 : job.memoryItems(), be.lockedDisks(),
                memory.fluidUsed(), memory.fluidCapacity(), memory.fluidTypes(), memory.fluidMaxTypes(),
                job == null ? 0 : job.memoryFluid(), contents, helpStep == null ? ItemResource.EMPTY : helpStep,
                helpTarget == null ? 0 : be.helpAmount());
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
        if (id == BUTTON_DISK_PUT || id == BUTTON_DISK_TAKE || id == BUTTON_DISK_TO_INVENTORY) {
            return advanced && be != null && clickDiskStack(id);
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
        } else if (slots.get(DISK_START).mayPlace(stack)) {
            moveItemStackTo(stack, DISK_START, UPGRADE_START, false);
        } else if (slots.get(UPGRADE_START).mayPlace(stack) || slots.get(UPGRADE_START + 1).mayPlace(stack)) {
            moveItemStackTo(stack, UPGRADE_START, PLAYER_START, false);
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
