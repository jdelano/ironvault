package dev.ironvault.menu;

import dev.ironvault.network.StorageNetwork;
import dev.ironvault.packet.GridActionPayload;
import dev.ironvault.packet.GridContentsPayload;
import dev.ironvault.packet.GridEntry;
import dev.ironvault.setup.ModMenus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import dev.ironvault.item.UpgradeItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * The Terminal menu. The item grid is not made of real slots: the server sends the list of
 * network contents and the client sends back click actions ({@link GridActionPayload}).
 */
public class GridMenu extends AbstractContainerMenu {
    /** Default size, used until a screen applies the player's chosen layout. */
    public static final int DEFAULT_COLUMNS = 9;
    public static final int DEFAULT_ROWS = 6;
    private static final int SYNC_INTERVAL = 10;

    protected final Inventory playerInventory;
    protected final @Nullable GridHost host;
    private int playerSlotStart;

    // Server side
    private @Nullable Map<ItemResource, Long> lastSent;
    private boolean lastConnected;
    private boolean lastPowered;
    private java.util.Set<ItemResource> lastCraftables = java.util.Set.of();
    private int syncTimer;
    private boolean forceSync = true;

    // Client side
    private List<GridEntry> clientEntries = new ArrayList<>();
    private boolean clientConnected = true;
    private boolean clientPowered = true;
    private java.util.Set<ItemResource> clientCraftables = java.util.Set.of();
    private int clientVersion;

    /** Item-area x of the upgrade slots, in a side panel left of the screen (wireless terminals only). */
    public static final int UPGRADE_X = -19;
    public static final int UPGRADE_Y = 18;

    /** First and count of the slots in the side panel (upgrade cards, or a Vault Chest's disk). */
    private int sideSlotStart = -1;
    private int sideSlotCount;

    public GridMenu(int id, Inventory inventory, @Nullable GridHost host, @Nullable Container upgrades) {
        this(ModMenus.TERMINAL.get(), id, inventory, host);
        addPlayerSlots();
        addUpgradeSlots(upgrades);
    }

    /** Client-side constructor; the opener writes whether this is a wireless terminal (with upgrade slots). */
    public static GridMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new GridMenu(id, inventory, null, buf.readBoolean() ? new SimpleContainer(UpgradeItem.SLOTS) : null);
    }

    protected void addUpgradeSlots(@Nullable Container upgrades) {
        if (upgrades == null) return;
        sideSlotStart = slots.size();
        sideSlotCount = upgrades.getContainerSize();
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            addSlot(new UpgradeSlot(upgrades, i, UPGRADE_X, UPGRADE_Y + i * 18, UpgradeItem.Type::forWireless));
        }
    }

    /** A single disk slot in the side panel (Vault Chest). */
    protected void addDiskSlot(Container disk) {
        sideSlotStart = slots.size();
        sideSlotCount = 1;
        addSlot(new Slot(disk, 0, UPGRADE_X, UPGRADE_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof dev.ironvault.item.StorageDiskItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                markDirty();
            }
        });
    }

    public boolean hasSidePanel() {
        return sideSlotStart >= 0;
    }

    public int sideSlotCount() {
        return sideSlotCount;
    }

    protected GridMenu(MenuType<?> type, int id, Inventory inventory, @Nullable GridHost host) {
        super(type, id);
        this.playerInventory = inventory;
        this.host = host;
    }

    /** Adds the player's inventory at the default layout's position (screens move it with {@link #applyLayout}). */
    protected void addPlayerSlots() {
        playerSlotStart = slots.size();
        addStandardInventorySlots(playerInventory, defaultLayout().sectionX(), defaultLayout().invY());
    }

    /** Height of the section between the item grid and the inventory (crafting grid, encoder), or 0 for none. */
    public int sectionHeight() {
        return 0;
    }

    public TerminalLayout defaultLayout() {
        return TerminalLayout.of(DEFAULT_COLUMNS, DEFAULT_ROWS - (sectionHeight() > 0 ? 2 : 0), sectionHeight());
    }

    /**
     * Moves the slots to match a layout. Only the client needs this: the server never uses slot
     * positions, so the two sides may disagree about them without harm.
     */
    public void applyLayout(TerminalLayout layout) {
        int x = layout.sectionX();
        for (int i = 0; i < 36; i++) {
            Slot s = slots.get(playerSlotStart + i);
            s.x = x + (i % 9) * 18;
            s.y = i < 27 ? layout.invY() + (i / 9) * 18 : layout.invY() + 58;
        }
    }

    public int playerSlotStart() {
        return playerSlotStart;
    }

    protected @Nullable StorageNetwork network() {
        return host == null ? null : host.getNetwork();
    }

    protected void markDirty() {
        forceSync = true;
    }

    // ---------------------------------------------------------------- client

    public List<GridEntry> getClientEntries() {
        return clientEntries;
    }

    public boolean isClientConnected() {
        return clientConnected;
    }

    public boolean isClientPowered() {
        return clientPowered;
    }

    /** Bumped every time new contents arrive, so the screen knows to re-sort. */
    public int getClientVersion() {
        return clientVersion;
    }

    /** Items the network's Autocrafters can make. */
    public java.util.Set<ItemResource> getClientCraftables() {
        return clientCraftables;
    }

    public void setClientEntries(boolean connected, boolean powered, List<GridEntry> entries, List<ItemResource> craftables) {
        this.clientCraftables = new java.util.HashSet<>(craftables);
        this.clientConnected = connected;
        this.clientPowered = powered;
        this.clientEntries = entries;
        this.clientVersion++;
    }

    // ---------------------------------------------------------------- server

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (host == null || !(playerInventory.player instanceof ServerPlayer player)) return;
        if (!forceSync && ++syncTimer < SYNC_INTERVAL) return;
        syncTimer = 0;
        forceSync = false;
        StorageNetwork network = host.getNetwork();
        Map<ItemResource, Long> snapshot = network == null ? Map.of() : network.snapshot();
        boolean connected = network != null;
        boolean powered = network != null && network.isPowered();
        java.util.Set<ItemResource> craftables = network == null ? java.util.Set.of() : network.patterns().keySet();
        if (connected == lastConnected && powered == lastPowered && Objects.equals(snapshot, lastSent)
                && craftables.equals(lastCraftables)) return;
        lastCraftables = new java.util.HashSet<>(craftables);
        lastSent = snapshot;
        lastConnected = connected;
        lastPowered = powered;
        List<GridEntry> entries = new ArrayList<>(snapshot.size());
        snapshot.forEach((res, amount) -> entries.add(new GridEntry(res, amount)));
        PacketDistributor.sendToPlayer(player, new GridContentsPayload(containerId, connected, powered, entries, new ArrayList<>(craftables)));
    }

    public void handleAction(ServerPlayer player, ItemResource resource, int action) {
        StorageNetwork network = network();
        if (network == null) return;
        ItemStack carried = getCarried();
        switch (action) {
            case GridActionPayload.PICKUP_STACK, GridActionPayload.PICKUP_HALF -> {
                if (resource.isEmpty()) return;
                if (carried.isEmpty()) {
                    int max = resource.getMaxStackSize();
                    if (action == GridActionPayload.PICKUP_HALF) {
                        long available = network.extract(resource, max, true);
                        max = (int) Math.max(1, (available + 1) / 2);
                    }
                    setCarried(network.extractStack(resource, max));
                } else if (resource.matches(carried) && carried.getCount() < carried.getMaxStackSize()) {
                    int want = action == GridActionPayload.PICKUP_HALF ? 1 : carried.getMaxStackSize() - carried.getCount();
                    carried.grow((int) network.extract(resource, want, false));
                } else {
                    setCarried(network.insertStack(carried));
                }
            }
            case GridActionPayload.MOVE_TO_INVENTORY -> {
                if (resource.isEmpty()) return;
                ItemStack stack = network.extractStack(resource, resource.getMaxStackSize());
                if (stack.isEmpty()) return;
                moveItemStackTo(stack, playerSlotStart, playerSlotStart + 36, true);
                if (!stack.isEmpty()) network.insertStack(stack);
            }
            case GridActionPayload.INSERT_CARRIED -> setCarried(network.insertStack(carried));
            case GridActionPayload.INSERT_ONE -> {
                if (!carried.isEmpty() && network.insert(ItemResource.of(carried), 1, false) == 1) carried.shrink(1);
            }
            default -> {
                return;
            }
        }
        markDirty();
        broadcastChanges();
    }

    /** Plans (and, if {@code start}, starts) crafting {@code amount} of {@code resource}; replies with a preview. */
    public void handleCraftRequest(ServerPlayer player, ItemResource resource, int amount, boolean start) {
        StorageNetwork network = network();
        if (network == null || !network.isPowered()) {
            reply(player, resource, amount, dev.ironvault.packet.CraftPlanPayload.NO_NETWORK, null);
            return;
        }
        dev.ironvault.crafting.CraftingPlan plan = dev.ironvault.crafting.CraftingPlan.plan(resource, amount, network.snapshot(), network.patterns());
        if (!plan.isPossible() || !start) {
            reply(player, resource, amount, plan.isPossible() ? dev.ironvault.packet.CraftPlanPayload.OK : dev.ironvault.packet.CraftPlanPayload.MISSING, plan);
            return;
        }
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = null;
        for (dev.ironvault.crafting.AutocrafterBlockEntity a : network.autocrafters()) {
            if (a.canAcceptJob() && (crafter == null || a.queueSize() < crafter.queueSize())) crafter = a;
        }
        if (crafter == null) {
            reply(player, resource, amount, dev.ironvault.packet.CraftPlanPayload.NO_CRAFTER, plan);
            return;
        }
        dev.ironvault.crafting.CraftingJob job = dev.ironvault.crafting.CraftingJob.start(plan, network, player.getUUID());
        if (job == null) {
            reply(player, resource, amount, dev.ironvault.packet.CraftPlanPayload.CHANGED, plan);
            return;
        }
        crafter.addJob(job);
        markDirty();
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.ironvault.craft.started", amount, resource.getHoverName())
                .withStyle(net.minecraft.ChatFormatting.GREEN));
        reply(player, resource, amount, dev.ironvault.packet.CraftPlanPayload.STARTED, plan);
    }

    private static List<GridEntry> entries(java.util.Map<ItemResource, Long> map) {
        List<GridEntry> list = new ArrayList<>();
        map.forEach((r, a) -> {
            if (list.size() < 256) list.add(new GridEntry(r, a));
        });
        return list;
    }

    private static void reply(ServerPlayer player, ItemResource resource, int amount, int state, dev.ironvault.crafting.@Nullable CraftingPlan plan) {
        PacketDistributor.sendToPlayer(player, new dev.ironvault.packet.CraftPlanPayload(resource, amount, state,
                plan == null ? List.of() : entries(plan.reserve),
                plan == null ? List.of() : entries(plan.missing),
                plan == null ? List.of() : entries(plan.crafted)));
    }

    /** Shift-clicking an inventory item sends it into the network. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < playerSlotStart || slotIndex >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        if (hasSidePanel()) {
            int playerEnd = playerSlotStart + 36;
            int sideEnd = sideSlotStart + sideSlotCount;
            if (slotIndex >= sideSlotStart && slotIndex < sideEnd) {
                // Card or disk back to the inventory
                moveItemStackTo(slot.getItem(), playerSlotStart, playerEnd, true);
                slot.setChanged();
                return ItemStack.EMPTY;
            }
            ItemStack stack = slot.getItem();
            if (stack.getItem() instanceof UpgradeItem) {
                // Cards fill every free compatible upgrade slot and are never stored in the network.
                UpgradeSlot.distribute(stack, slots, sideSlotStart, sideEnd);
                slot.setChanged();
                return ItemStack.EMPTY;
            }
            if (stack.getItem() instanceof dev.ironvault.item.StorageDiskItem && !slots.get(sideSlotStart).hasItem()
                    && slots.get(sideSlotStart).mayPlace(stack)) {
                slots.get(sideSlotStart).setByPlayer(stack.split(1));
                slot.setChanged();
                return ItemStack.EMPTY;
            }
        }
        StorageNetwork network = network();
        if (network == null || !slot.hasItem()) return ItemStack.EMPTY;
        slot.set(network.insertStack(slot.getItem()));
        markDirty();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return host == null || host.isStillValid(player);
    }
}
