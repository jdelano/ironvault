package dev.ironvault.menu;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.item.WirelessCards;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.packet.FluidActionPayload;
import dev.ironvault.packet.FluidEntry;
import dev.ironvault.packet.GridActionPayload;
import dev.ironvault.packet.GridContentsPayload;
import dev.ironvault.packet.GridEntry;
import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModMenus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * The Terminal menu. The item grid is not made of real slots: the server sends the list of
 * network contents and the client sends back click actions ({@link GridActionPayload}).
 */
public class GridMenu extends AbstractContainerMenu implements TerminalMenu {
    /** Default size, used until a screen applies the player's chosen layout. */
    public static final int DEFAULT_COLUMNS = 9;
    public static final int DEFAULT_ROWS = 6;
    private static final int SYNC_INTERVAL = 10;
    /** Where the network's items stood at the last update that went out whole. */
    private StorageNetwork.ItemSync syncedItems = StorageNetwork.ItemSync.NONE;
    private boolean staggered;

    protected final Inventory playerInventory;
    protected final @Nullable GridHost host;
    private int playerSlotStart;
    private @Nullable TerminalKind universalTab;

    // Server side
    /** What the client has been sent (server) and the client's copy of the contents (client). */
    private final GridSync sync = new GridSync();
    private final GridSync.Contents clientContents = new GridSync.Contents();
    private int syncTimer;
    private boolean forceSync = true;

    // Client side
    private List<GridEntry> clientEntries = new ArrayList<>();
    private List<FluidEntry> clientFluids = new ArrayList<>();
    private List<dev.ironvault.packet.ChemicalEntry> clientChemicals = new ArrayList<>();
    private boolean clientConnected = true;
    private boolean clientPowered = true;
    private boolean clientStorage = true;
    private java.util.Set<net.neoforged.neoforge.transfer.resource.Resource> clientCraftables = java.util.Set.of();
    private int clientVersion;

    /**
     * Item-area x of the side panel's slots (a wireless terminal's cards, a Vault Chest's disk) until the window's size is
     * known: {@link #applyLayout} puts them right of the window ({@link #sideSlotX}).
     */
    public static final int UPGRADE_X = 184;
    public static final int UPGRADE_Y = UpgradePanel.SLOT_Y;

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
        GridMenu menu = new GridMenu(id, inventory, null, buf.readBoolean() ? new SimpleContainer(dev.ironvault.item.WirelessTerminalItem.SLOTS) : null);
        menu.setUniversalTab(TerminalKind.readTab(buf));
        return menu;
    }

    @Override
    public @Nullable GridHost host() {
        return host;
    }

    @Override
    public @Nullable TerminalKind universalTab() {
        return universalTab;
    }

    @Override
    public void setUniversalTab(@Nullable TerminalKind tab) {
        this.universalTab = tab;
    }

    private boolean wireless;

    @Override
    public boolean wireless() {
        return wireless || upgrades != null;
    }

    @Override
    public void setWireless(boolean wireless) {
        this.wireless = wireless;
    }

    protected void addUpgradeSlots(@Nullable Container upgrades) {
        if (upgrades == null) return;
        this.upgrades = upgrades;
        sideSlotStart = slots.size();
        sideSlotCount = upgrades.getContainerSize();
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            addSlot(new UpgradeSlot(upgrades, i, UPGRADE_X, UPGRADE_Y + i * 18, UpgradeItem.Type::forTerminal));
        }
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return upgrades instanceof ItemUpgradeContainer c ? WirelessCards.magnetMode(c.stack()) : magnetMode;
            }

            @Override
            public void set(int value) {
                magnetMode = value;
            }
        });
    }

    /** A wireless terminal's cards (null for other terminals). */
    private @Nullable Container upgrades;
    /** The Magnet Card's mode, as the client last heard it. */
    private int magnetMode;
    /** Cycles the Magnet Card's mode on the terminal the player holds. */
    public static final int BUTTON_MAGNET = 100;
    /** Opens the terminal's Auto-stock list. */
    public static final int BUTTON_AUTO_STOCK = 101;

    public boolean hasCard(UpgradeItem.Type type) {
        return upgrades != null && UpgradeItem.count(upgrades, type) > 0;
    }

    /** The Magnet Card's mode (see {@link WirelessCards#magnetMode}). */
    public int magnetMode() {
        return magnetMode;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_AUTO_STOCK && hasCard(UpgradeItem.Type.AUTO_STOCK)) {
            if (upgrades instanceof ItemUpgradeContainer c && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                dev.ironvault.item.WirelessTerminalItem.openAutoStock(sp, c.slot());
            }
            return true;
        }
        if (id != BUTTON_MAGNET || !hasCard(UpgradeItem.Type.MAGNET)) return false;
        if (upgrades instanceof ItemUpgradeContainer c) {
            ItemStack terminal = c.stack();
            terminal.set(ModComponents.MAGNET_MODE.get(), (WirelessCards.magnetMode(terminal) + 1) % WirelessCards.MAGNET_MODES);
        }
        return true;
    }

    /**
     * Wireless terminals keep their cards and pattern slots on the item, so the terminal must not move while its
     * screen is open: clicks on its slot, and hotbar swaps into it, are ignored.
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        int held = host == null ? -1 : host.terminalSlot();
        if (held >= 0) {
            if (input == ContainerInput.SWAP && button == held) return;
            if (slotIndex >= 0 && slotIndex < slots.size()) {
                Slot slot = slots.get(slotIndex);
                if (slot.container == playerInventory && slot.getContainerSlot() == held) return;
            }
        }
        super.clicked(slotIndex, button, input, player);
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
        // The side panel hangs off the window's right edge, so tabs on the left never have a gap beside them
        for (int i = 0; hasSidePanel() && i < sideSlotCount; i++) slots.get(sideSlotStart + i).x = sideSlotX(layout.width());
    }

    /** Left edge of the side panel, for a window this wide: just right of it, as the Importer's and Exporter's are. */
    public static int sidePanelX(int windowWidth) {
        return windowWidth + 1;
    }

    /** Item-area x of the side panel's slots, for a window this wide. */
    public static int sideSlotX(int windowWidth) {
        return sidePanelX(windowWidth) + 7;
    }

    public int playerSlotStart() {
        return playerSlotStart;
    }

    public @Nullable StorageNetwork network() {
        return host == null ? null : host.getNetwork();
    }

    protected void markDirty() {
        forceSync = true;
    }

    // ---------------------------------------------------------------- client

    public List<GridEntry> getClientEntries() {
        return clientEntries;
    }

    public List<FluidEntry> getClientFluids() {
        return clientFluids;
    }

    public List<dev.ironvault.packet.ChemicalEntry> getClientChemicals() {
        return clientChemicals;
    }

    public boolean isClientConnected() {
        return clientConnected;
    }

    public boolean isClientPowered() {
        return clientPowered;
    }

    /** Whether the network has anywhere to store things (a disk in a Disk Drive or Vault Chest, or a Storage Bus). */
    public boolean hasClientStorage() {
        return clientStorage;
    }

    /** Bumped every time new contents arrive, so the screen knows to re-sort. */
    public int getClientVersion() {
        return clientVersion;
    }

    /** Items, fluids and chemicals the network's Autocrafters and Pattern Providers can make. */
    public java.util.Set<net.neoforged.neoforge.transfer.resource.Resource> getClientCraftables() {
        return clientCraftables;
    }

    /** Applies an update from the server: the first starts from nothing, later ones change only what changed. */
    public void applyClientUpdate(GridContentsPayload update) {
        clientContents.apply(update);
        this.clientCraftables = clientContents.craftables();
        this.clientConnected = update.connected();
        this.clientPowered = update.powered();
        this.clientStorage = update.storage();
        List<GridEntry> entries = new ArrayList<>(clientContents.items().size());
        clientContents.items().forEach((res, amount) -> entries.add(new GridEntry(res, amount)));
        List<FluidEntry> fluids = new ArrayList<>(clientContents.fluids().size());
        clientContents.fluids().forEach((res, amount) -> fluids.add(new FluidEntry(res, amount)));
        List<dev.ironvault.packet.ChemicalEntry> chemicals = new ArrayList<>(clientContents.chemicals().size());
        clientContents.chemicals().forEach((res, amount) -> chemicals.add(new dev.ironvault.packet.ChemicalEntry(res, amount)));
        this.clientEntries = entries;
        this.clientFluids = fluids;
        this.clientChemicals = chemicals;
        this.clientVersion++;
    }

    // ---------------------------------------------------------------- server

    @Override
    public void broadcastChanges() {
        long profile = dev.ironvault.TickProfiler.begin();
        try {
            broadcastNow();
        } finally {
            if (profile != 0L) dev.ironvault.TickProfiler.end("terminal window open: " + getClass().getSimpleName(), profile);
        }
    }

    private void broadcastNow() {
        super.broadcastChanges();
        if (host == null || !(playerInventory.player instanceof ServerPlayer player)) return;
        if (!forceSync && ++syncTimer < SYNC_INTERVAL) return;
        syncTimer = 0;
        forceSync = false;
        StorageNetwork network = host.getNetwork();
        // Read-only live views: the sync only reads them, so nothing is copied
        Map<ItemResource, Long> snapshot = network == null ? Map.of() : network.itemTotals();
        Map<FluidResource, Long> fluids = network == null ? Map.of() : network.fluidTotals();
        Map<dev.ironvault.storage.ChemicalResource, Long> chemicals = network == null ? Map.of() : network.chemicalTotals();
        // A terminal alone on its network (on the side of an empty space, or with nothing next to it) isn't connected to
        // anything; a Vault Chest on its own is its own storage, so it counts as connected
        boolean connected = network != null && (network.size() > 1 || network.isPortable()
                || network.blockEntities().stream().anyMatch(be -> be instanceof dev.ironvault.block.entity.VaultChestBlockEntity));
        boolean powered = network != null && network.isPowered();
        boolean storage = powered && (!network.storages().isEmpty() || !network.fluidStorages().isEmpty() || !network.chemicalStorages().isEmpty());
        // Fluids and chemicals too: a terminal can ask for any of them
        java.util.Set<net.neoforged.neoforge.transfer.resource.Resource> craftables = network == null ? java.util.Set.of() : network.patterns().keySet();
        // Only what changed since the last update that went out whole, where the network can tell
        StorageNetwork.ItemSync point = network == null ? StorageNetwork.ItemSync.NONE : network.itemSyncPoint();
        java.util.Set<ItemResource> changed = network == null ? null : network.itemChangesSince(syncedItems);
        GridContentsPayload update = sync.next(containerId, connected, powered, storage, snapshot, changed, fluids, chemicals, craftables,
                player.level().registryAccess());
        if (update != null) PacketDistributor.sendToPlayer(player, update);
        // A big change goes out a piece at a time, one piece a tick
        if (sync.hasMore()) {
            forceSync = true;
        } else {
            syncedItems = point;
            // Spread players' terminals over the interval rather than all syncing on the same tick
            if (!staggered) {
                staggered = true;
                syncTimer = Math.floorMod(player.getId(), SYNC_INTERVAL);
            }
        }
    }

    /** Fills the fluid container on the cursor from the network, or empties it into the network. */
    public void handleFluidAction(ServerPlayer player, FluidResource resource, int action) {
        StorageNetwork network = network();
        if (network == null || getCarried().isEmpty()) return;
        ResourceHandler<FluidResource> handler = ItemAccess.forPlayerCursor(player, this).getCapability(Capabilities.Fluid.ITEM);
        if (handler == null) return;
        boolean moved = switch (action) {
            case FluidActionPayload.FILL -> !resource.isEmpty() && fill(network, handler, resource) > 0;
            case FluidActionPayload.EMPTY -> empty(network, handler) > 0;
            default -> false;
        };
        if (!moved) return;
        player.level().playSound(null, player.blockPosition(), action == FluidActionPayload.FILL
                ? net.minecraft.sounds.SoundEvents.BUCKET_FILL : net.minecraft.sounds.SoundEvents.BUCKET_EMPTY,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1f);
        markDirty();
        broadcastChanges();
    }

    /** Fills the Mekanism chemical tank on the cursor from the network, or empties it into the network. */
    public void handleChemicalAction(ServerPlayer player, dev.ironvault.storage.ChemicalResource resource, int action) {
        StorageNetwork network = network();
        ItemStack carried = getCarried();
        if (network == null || carried.isEmpty() || carried.getCount() != 1) return;
        dev.ironvault.storage.ChemicalHandler tank = dev.ironvault.storage.Chemicals.item(carried);
        if (tank == null) return;
        long moved = switch (action) {
            case dev.ironvault.packet.ChemicalActionPayload.FILL -> resource.isEmpty() ? 0 : fillChemical(network, tank, resource);
            case dev.ironvault.packet.ChemicalActionPayload.EMPTY -> emptyChemical(network, tank);
            default -> 0;
        };
        if (moved <= 0) return;
        setCarried(carried);
        player.level().playSound(null, player.blockPosition(), action == dev.ironvault.packet.ChemicalActionPayload.FILL
                ? net.minecraft.sounds.SoundEvents.BUCKET_FILL : net.minecraft.sounds.SoundEvents.BUCKET_EMPTY,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1f);
        markDirty();
        broadcastChanges();
    }

    /**
     * Moves as much of a chemical as the tank takes from the network into it; returns the amount moved. Mekanism's tank
     * items take only so much per transfer (their rate), so it goes round until the tank is full or the network empty.
     */
    public static long fillChemical(StorageNetwork network, dev.ironvault.storage.ChemicalHandler tank, dev.ironvault.storage.ChemicalResource chemical) {
        long total = 0;
        for (int round = 0; round < MAX_TANK_ROUNDS; round++) {
            long available = network.extractChemical(chemical, Long.MAX_VALUE, true);
            long fits = available <= 0 ? 0 : tank.insert(chemical, available, true);
            if (fits <= 0) break;
            long taken = network.extractChemical(chemical, fits, false);
            long filled = tank.insert(chemical, taken, false);
            if (filled < taken) network.insertChemical(chemical, taken - filled, false);
            if (filled <= 0) break;
            total += filled;
        }
        return total;
    }

    /** Transfers in one fill or empty at most (a Mekanism tank item's rate times this is what one click can move). */
    private static final int MAX_TANK_ROUNDS = 4096;

    /** Moves the tank's chemicals into the network, as much as fits; returns the amount moved. */
    public static long emptyChemical(StorageNetwork network, dev.ironvault.storage.ChemicalHandler tank) {
        long moved = 0;
        for (int i = 0; i < tank.tanks(); i++) {
            for (int round = 0; round < MAX_TANK_ROUNDS; round++) {
                dev.ironvault.storage.ChemicalResource chemical = tank.resource(i);
                if (chemical.isEmpty()) break;
                long drainable = tank.extract(chemical, tank.amount(i), true);
                long accepted = drainable <= 0 ? 0 : network.insertChemical(chemical, drainable, true);
                if (accepted <= 0) break;
                long drained = tank.extract(chemical, accepted, false);
                long stored = network.insertChemical(chemical, drained, false);
                if (stored < drained) tank.insert(chemical, drained - stored, false);
                if (stored <= 0) break;
                moved += stored;
            }
        }
        return moved;
    }

    /** Moves as much of {@code resource} as the container takes from the network into it; returns the amount moved. */
    public static long fill(StorageNetwork network, ResourceHandler<FluidResource> container, FluidResource resource) {
        long available = network.extractFluid(resource, Integer.MAX_VALUE, true);
        if (available <= 0) return 0;
        int fits;
        try (Transaction tx = Transaction.openRoot()) {
            fits = container.insert(resource, (int) available, tx);
        }
        if (fits <= 0) return 0;
        long taken = network.extractFluid(resource, fits, false);
        int filled;
        try (Transaction tx = Transaction.openRoot()) {
            filled = container.insert(resource, (int) taken, tx);
            tx.commit();
        }
        if (filled < taken) network.insertFluid(resource, taken - filled, false);
        return filled;
    }

    /** Moves the first fluid in the container into the network, as much as fits; returns the amount moved. */
    public static long empty(StorageNetwork network, ResourceHandler<FluidResource> container) {
        for (int i = 0; i < container.size(); i++) {
            FluidResource fluid = container.getResource(i);
            if (fluid.isEmpty()) continue;
            int drainable;
            try (Transaction tx = Transaction.openRoot()) {
                drainable = container.extract(fluid, Integer.MAX_VALUE, tx);
            }
            if (drainable <= 0) continue;
            long accepted = network.insertFluid(fluid, drainable, true);
            if (accepted <= 0) continue;
            int drained;
            try (Transaction tx = Transaction.openRoot()) {
                drained = container.extract(fluid, (int) accepted, tx);
                tx.commit();
            }
            if (drained > 0) return network.insertFluid(fluid, drained, false);
        }
        return 0;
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

    /** The most a terminal may ask for at once: 100,000 items, or 100,000 buckets of a fluid or chemical (in mB). */
    public static int maxRequest(net.neoforged.neoforge.transfer.resource.Resource resource) {
        return dev.ironvault.crafting.Resources.bucketed(resource) ? 100_000_000 : 100_000;
    }

    /** What came of a crafting request: its state (see {@link dev.ironvault.packet.CraftPlanPayload}), the plan, the memory. */
    public record CraftOutcome(int state, dev.ironvault.crafting.@Nullable CraftingPlan plan, dev.ironvault.packet.CraftPlanPayload.Memory memory) {
    }

    /**
     * Plans (and, if {@code start}, starts) crafting {@code amount} of {@code resource}, an item, fluid or chemical (fluids
     * and chemicals in mB); replies with a preview. The job goes to the least busy Autocrafter whose crafting memory can
     * hold its intermediates.
     */
    public void handleCraftRequest(ServerPlayer player, net.neoforged.neoforge.transfer.resource.Resource resource, int amount, boolean start) {
        CraftOutcome outcome = request(player, resource, amount, start);
        reply(player, resource, amount, outcome.state(), outcome.plan(), outcome.memory());
    }

    /** As {@link #handleCraftRequest}, without the reply. */
    public CraftOutcome request(ServerPlayer player, net.neoforged.neoforge.transfer.resource.Resource resource, int amount, boolean start) {
        StorageNetwork network = network();
        if (network == null || !network.isPowered()) {
            return new CraftOutcome(dev.ironvault.packet.CraftPlanPayload.NO_NETWORK, null, dev.ironvault.packet.CraftPlanPayload.Memory.NONE);
        }
        dev.ironvault.crafting.CraftingPlan plan = network.plan(resource, amount, network.resourceStock(), network.patterns());
        List<dev.ironvault.crafting.AutocrafterBlockEntity> crafters = network.autocrafters();
        long bestItems = 0;
        int bestTypes = 0;
        long bestFluid = 0;
        int bestFluidTypes = 0;
        for (dev.ironvault.crafting.AutocrafterBlockEntity a : crafters) {
            dev.ironvault.crafting.CraftingMemory m = a.memory();
            bestItems = Math.max(bestItems, m.capacity());
            bestTypes = Math.max(bestTypes, m.maxTypes());
            bestFluid = Math.max(bestFluid, m.fluidCapacity());
            bestFluidTypes = Math.max(bestFluidTypes, m.fluidMaxTypes());
        }
        var memory = new dev.ironvault.packet.CraftPlanPayload.Memory(plan.memoryItems(), plan.memoryTypes(), bestItems, bestTypes,
                plan.memoryFluid(), plan.memoryFluidTypes(), bestFluid, bestFluidTypes);
        boolean fits = dev.ironvault.crafting.JobPlacement.anyFits(crafters, plan);
        if (!plan.isPossible() || !start) {
            int state = !plan.isPossible() ? dev.ironvault.packet.CraftPlanPayload.MISSING
                    : crafters.isEmpty() ? dev.ironvault.packet.CraftPlanPayload.NO_AUTOCRAFTER
                    : !fits ? dev.ironvault.packet.CraftPlanPayload.NO_MEMORY : dev.ironvault.packet.CraftPlanPayload.OK;
            return new CraftOutcome(state, plan, memory);
        }
        dev.ironvault.crafting.AutocrafterBlockEntity crafter = dev.ironvault.crafting.JobPlacement.pick(crafters, plan);
        if (crafter == null) {
            int state = crafters.isEmpty() ? dev.ironvault.packet.CraftPlanPayload.NO_AUTOCRAFTER
                    : fits ? dev.ironvault.packet.CraftPlanPayload.NO_CRAFTER : dev.ironvault.packet.CraftPlanPayload.NO_MEMORY;
            return new CraftOutcome(state, plan, memory);
        }
        dev.ironvault.crafting.CraftingJob job = dev.ironvault.crafting.CraftingJob.start(plan, network, player.getUUID());
        if (job == null) return new CraftOutcome(dev.ironvault.packet.CraftPlanPayload.CHANGED, plan, memory);
        crafter.addJob(job);
        markDirty();
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.ironvault.craft.started",
                dev.ironvault.crafting.Resources.line(resource, amount)).withStyle(net.minecraft.ChatFormatting.GREEN));
        return new CraftOutcome(dev.ironvault.packet.CraftPlanPayload.STARTED, plan, memory);
    }

    private static List<dev.ironvault.packet.ResourceEntry> entries(java.util.Map<net.neoforged.neoforge.transfer.resource.Resource, Long> map) {
        List<dev.ironvault.packet.ResourceEntry> list = new ArrayList<>();
        map.forEach((r, a) -> {
            if (list.size() < 256) list.add(new dev.ironvault.packet.ResourceEntry(r, a));
        });
        return list;
    }

    private static void reply(ServerPlayer player, net.neoforged.neoforge.transfer.resource.Resource resource, int amount, int state,
                              dev.ironvault.crafting.@Nullable CraftingPlan plan,
                              dev.ironvault.packet.CraftPlanPayload.Memory memory) {
        PacketDistributor.sendToPlayer(player, new dev.ironvault.packet.CraftPlanPayload(resource, amount, state,
                plan == null ? List.of() : entries(plan.reserve),
                plan == null ? List.of() : entries(plan.missing),
                plan == null ? List.of() : entries(plan.crafted), memory,
                plan == null ? List.of() : dev.ironvault.crafting.PlanTree.build(plan, resource, amount).stream()
                        .map(n -> new dev.ironvault.packet.CraftPlanPayload.TreeNode(n.resource(), n.amount(), n.depth(), n.kind())).toList()));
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
