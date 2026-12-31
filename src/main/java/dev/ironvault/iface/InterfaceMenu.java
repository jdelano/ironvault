package dev.ironvault.iface;

import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.UpgradeSlot;
import dev.ironvault.menu.TextMenu;
import dev.ironvault.packet.InterfaceStatePayload;
import dev.ironvault.setup.ModMenus;
import dev.ironvault.storage.TagFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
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
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * An Interface's window: its entries (ghost slots: the item or fluid each keeps ready for pipes) and, in an
 * Advanced Interface, more rows with Stack Upgrades, the chosen entry's amounts and the filter on what pipes may put
 * in. Entry amounts come from the server in an {@link InterfaceStatePayload}; edits go back in an InterfaceEditPayload.
 */
public class InterfaceMenu extends AbstractContainerMenu implements TextMenu {
    public static final int GRID_X = 8;
    public static final int ADVANCED_GRID_Y = 18;
    public static final int BASIC_GRID_Y = 30;
    public static final int ADVANCED_INVENTORY_Y = 158;
    public static final int BASIC_INVENTORY_Y = 96;
    public static final int BASIC_W = 176;
    public static final int ADVANCED_W = 290;
    /** The Advanced Interface's card slots (Stack Upgrades, an Autocrafting Card), then the FE Card's, in the upgrade panel. */
    public static final int UPGRADE_SLOT = InterfaceLogic.MAX_ENTRIES;
    public static final int ENERGY_SLOT = UPGRADE_SLOT + InterfaceLogic.UPGRADE_SLOTS;
    /** The Accelerator Cards' slots, after the FE Card's (shown above it in the panel). */
    public static final int ACCELERATOR_SLOT = ENERGY_SLOT + 1;
    public static final int PLAYER_START = ACCELERATOR_SLOT + dev.ironvault.power.Accelerator.SLOTS;
    public static final int BUTTON_ACCEPT = 0;
    public static final int BUTTON_EXACT = 1;
    /** Power priority down or up by one, or by ten. */
    public static final int BUTTON_PRIORITY_DOWN = 2;
    public static final int BUTTON_PRIORITY_UP = 3;
    public static final int BUTTON_PRIORITY_DOWN_10 = 4;
    public static final int BUTTON_PRIORITY_UP_10 = 5;
    /** Moves entry {@code n} on to its next mode: {@code BUTTON_MODE + n}. */
    public static final int BUTTON_MODE = 100;
    public static final int FIELD_TAGS = 0;
    private static final int SYNC_INTERVAL = 5;

    /** One entry as the screen sees it: its amounts, what it holds ready, and how much the network has. */
    /** {@code held}: what it holds ready, or for an entry that pushes or pulls, what the blocks it's attached to hold. */
    public record EntryView(int keep, int min, int limit, int held, long stored, int mode) {
        public static final EntryView EMPTY = new EntryView(0, 0, 0, 0, 0, 0);
        public static final StreamCodec<RegistryFriendlyByteBuf, EntryView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, EntryView::keep,
                ByteBufCodecs.VAR_INT, EntryView::min,
                ByteBufCodecs.VAR_INT, EntryView::limit,
                ByteBufCodecs.VAR_INT, EntryView::held,
                ByteBufCodecs.VAR_LONG, EntryView::stored,
                ByteBufCodecs.VAR_INT, EntryView::mode,
                EntryView::new);

        public InterfaceLogic.Mode modeValue() {
            InterfaceLogic.Mode[] all = InterfaceLogic.Mode.values();
            return mode >= 0 && mode < all.length ? all[mode] : InterfaceLogic.Mode.KEEP;
        }
    }

    private final Container config;
    private final Container upgrades;
    private final Container energyCard;
    private final Container accelerators;
    private final ContainerData data;
    private final @Nullable InterfaceLogic logic;
    private final Predicate<Player> valid;
    private final boolean advanced;
    private final String tags;
    private @Nullable ServerPlayer player;
    private List<EntryView> sent = List.of();
    private int syncTimer;
    private List<EntryView> clientEntries = List.of();

    private InterfaceMenu(int id, Inventory inventory, Container config, Container upgrades, Container energyCard, Container accelerators,
                          ContainerData data, @Nullable InterfaceLogic logic, Predicate<Player> valid, boolean advanced, String tags) {
        super(ModMenus.INTERFACE.get(), id);
        this.config = config;
        this.upgrades = upgrades;
        this.energyCard = energyCard;
        this.accelerators = accelerators;
        this.data = data;
        this.logic = logic;
        this.valid = valid;
        this.advanced = advanced;
        this.tags = tags;
        if (inventory.player instanceof ServerPlayer sp) player = sp;
        int gridY = advanced ? ADVANCED_GRID_Y : BASIC_GRID_Y;
        for (int i = 0; i < InterfaceLogic.MAX_ENTRIES; i++) {
            int entry = i;
            addSlot(new Slot(config, i, GRID_X + (i % InterfaceLogic.COLUMNS) * 18, gridY + (i / InterfaceLogic.COLUMNS) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean isActive() {
                    return entry < unlockedEntries();
                }
            });
        }
        int panelX = dev.ironvault.menu.UpgradePanel.slotX(advanced ? ADVANCED_W : BASIC_W);
        // An Advanced Interface takes Stack Upgrades and an Autocrafting Card; a regular one just the Autocrafting Card
        for (int i = 0; i < InterfaceLogic.UPGRADE_SLOTS; i++) {
            boolean used = advanced || i == 0;
            java.util.function.Predicate<UpgradeItem.Type> takes = advanced ? t -> InterfaceLogic.cardLimit(t) > 0 : t -> t == UpgradeItem.Type.AUTOCRAFTING;
            addSlot(new UpgradeSlot(upgrades, i, panelX, dev.ironvault.menu.UpgradePanel.slotY(i), takes) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return used && super.mayPlace(stack);
                }

                @Override
                public boolean isActive() {
                    return used;
                }
            });
        }
        // The Accelerator Cards, then the FE Card with its priority under it
        int base = advanced ? InterfaceLogic.UPGRADE_SLOTS : 1;
        addSlot(new UpgradeSlot(energyCard, 0, panelX, dev.ironvault.menu.UpgradePanel.slotY(base + dev.ironvault.power.Accelerator.SLOTS),
                t -> t == UpgradeItem.Type.ENERGY));
        for (int i = 0; i < dev.ironvault.power.Accelerator.SLOTS; i++) {
            addSlot(new UpgradeSlot(accelerators, i, panelX, dev.ironvault.menu.UpgradePanel.slotY(base + i), t -> t == UpgradeItem.Type.ACCELERATOR));
        }
        addDataSlots(data);
        addStandardInventorySlots(inventory, 8, advanced ? ADVANCED_INVENTORY_Y : BASIC_INVENTORY_Y);
    }

    public static InterfaceMenu server(int id, Inventory inventory, InterfaceLogic logic, Predicate<Player> valid) {
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> logic.accept().ordinal();
                    case 1 -> logic.exact() ? 1 : 0;
                    default -> logic.energy().priority() + dev.ironvault.power.EnergySupply.MAX_PRIORITY; // kept non-negative for syncing
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 3;
            }
        };
        return new InterfaceMenu(id, inventory, logic.config(), logic.upgrades(), logic.energy().card(), logic.accelerator().cards(), data, logic, valid,
                logic.advanced(),
                logic.tags().text());
    }

    public static void writeOpenData(FriendlyByteBuf buf, InterfaceLogic logic) {
        buf.writeBoolean(logic.advanced());
        buf.writeUtf(logic.tags().text(), TagFilter.MAX_LENGTH);
    }

    public static InterfaceMenu client(int id, Inventory inventory, FriendlyByteBuf buf) {
        boolean advanced = buf.readBoolean();
        String tags = buf.readUtf(TagFilter.MAX_LENGTH);
        return new InterfaceMenu(id, inventory, new SimpleContainer(InterfaceLogic.MAX_ENTRIES), new SimpleContainer(InterfaceLogic.UPGRADE_SLOTS), new SimpleContainer(1),
                new SimpleContainer(dev.ironvault.power.Accelerator.SLOTS), new SimpleContainerData(3), null, p -> true, advanced, tags);
    }

    public boolean advanced() {
        return advanced;
    }

    public String tags() {
        return tags;
    }

    public InterfaceLogic.Accept accept() {
        InterfaceLogic.Accept[] all = InterfaceLogic.Accept.values();
        int i = data.get(0);
        return i >= 0 && i < all.length ? all[i] : InterfaceLogic.Accept.ANYTHING;
    }

    public boolean exact() {
        return data.get(1) != 0;
    }

    public int unlockedRows() {
        return InterfaceLogic.unlockedRows(advanced, upgrades);
    }

    public boolean hasAutocraftingCard() {
        return UpgradeItem.count(upgrades, UpgradeItem.Type.AUTOCRAFTING) > 0;
    }

    /** Whether the FE Card is in, so the Interface powers the machines next to it. */
    public boolean hasEnergyCard() {
        return UpgradeItem.is(energyCard.getItem(0), UpgradeItem.Type.ENERGY);
    }

    public int priority() {
        return data.get(2) - dev.ironvault.power.EnergySupply.MAX_PRIORITY;
    }

    /** How many times as fast the machines run with the Accelerator Cards in (1 without). */
    public int speed() {
        return 1 << Math.min(UpgradeItem.count(accelerators, UpgradeItem.Type.ACCELERATOR), dev.ironvault.Config.acceleratorMaxCards());
    }

    /** Slots in the upgrade panel, for placing the FE Card's priority under them. */
    public int panelSlots() {
        return (advanced ? InterfaceLogic.UPGRADE_SLOTS : 1) + dev.ironvault.power.Accelerator.SLOTS + 1;
    }

    public int unlockedEntries() {
        return InterfaceLogic.COLUMNS * unlockedRows();
    }

    public ItemStack target(int entry) {
        return config.getItem(entry);
    }

    /** Client side: an entry's amounts (blank until the server has sent them). */
    public EntryView entry(int entry) {
        return entry >= 0 && entry < clientEntries.size() ? clientEntries.get(entry) : EntryView.EMPTY;
    }

    public void setClientEntries(List<EntryView> entries) {
        clientEntries = entries;
    }

    /** Sets an entry's item (from a click with an item, or a JEI drag). */
    public void setTarget(int entry, ItemStack stack) {
        if (entry < 0 || entry >= unlockedEntries()) return;
        if (logic != null) logic.setTarget(entry, stack);
        else config.setItem(entry, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    public void edit(int entry, int keep, int min, int limit) {
        if (logic != null && entry >= 0 && entry < unlockedEntries()) logic.edit(entry, keep, min, limit);
    }

    @Override
    public void setText(Player player, int field, String value) {
        if (logic != null && advanced && field == FIELD_TAGS) logic.setTags(value);
    }

    /**
     * Clicking an entry picks what is held: left-click with a filled bucket (or tank) picks its fluid, right-click
     * the item itself. Right-clicking it empty-handed clears it.
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < InterfaceLogic.MAX_ENTRIES) {
            if (input != ContainerInput.PICKUP && input != ContainerInput.QUICK_MOVE) return;
            ItemStack carried = getCarried();
            if (!carried.isEmpty()) setTarget(slotIndex, GhostFluid.ghostFrom(carried, button == 0));
            else if (button == 1) setTarget(slotIndex, ItemStack.EMPTY);
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= BUTTON_PRIORITY_DOWN && id <= BUTTON_PRIORITY_UP_10) {
            int delta = switch (id) {
                case BUTTON_PRIORITY_DOWN -> -1;
                case BUTTON_PRIORITY_UP -> 1;
                case BUTTON_PRIORITY_DOWN_10 -> -10;
                default -> 10;
            };
            if (logic != null) logic.energy().setPriority(logic.energy().priority() + delta);
            return true;
        }
        if (!advanced) return false;
        if (id >= BUTTON_MODE && id < BUTTON_MODE + InterfaceLogic.MAX_ENTRIES) {
            if (logic != null) logic.cycleMode(id - BUTTON_MODE);
            return true;
        }
        if (id == BUTTON_ACCEPT) {
            if (logic != null) logic.cycleAccept();
            return true;
        }
        if (id == BUTTON_EXACT) {
            if (logic != null) logic.toggleExact();
            return true;
        }
        return false;
    }

    /** Shift-click: a Stack Upgrade, Autocrafting Card or FE Card goes into its slot; any other item becomes the first free entry. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < UPGRADE_SLOT) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (slotIndex >= UPGRADE_SLOT && slotIndex < PLAYER_START) {
            ItemStack copy = stack.copy();
            if (!moveItemStackTo(stack, PLAYER_START, PLAYER_START + 36, true)) return ItemStack.EMPTY;
            slot.setChanged();
            return copy;
        }
        if (UpgradeItem.is(stack, UpgradeItem.Type.ENERGY)) {
            UpgradeSlot.distribute(stack, slots, ENERGY_SLOT, ENERGY_SLOT + 1);
            return ItemStack.EMPTY;
        }
        if (UpgradeItem.is(stack, UpgradeItem.Type.ACCELERATOR)) {
            UpgradeSlot.distribute(stack, slots, ACCELERATOR_SLOT, PLAYER_START);
            return ItemStack.EMPTY;
        }
        if (advanced && (UpgradeItem.is(stack, UpgradeItem.Type.STACK) || UpgradeItem.is(stack, UpgradeItem.Type.AUTOCRAFTING))) {
            UpgradeSlot.distribute(stack, slots, UPGRADE_SLOT, ENERGY_SLOT);
            return ItemStack.EMPTY;
        }
        if (!advanced && UpgradeItem.is(stack, UpgradeItem.Type.AUTOCRAFTING)) {
            UpgradeSlot.distribute(stack, slots, UPGRADE_SLOT, UPGRADE_SLOT + 1);
            return ItemStack.EMPTY;
        }
        int free = -1;
        for (int i = 0; i < unlockedEntries(); i++) {
            ItemStack t = config.getItem(i);
            if (ItemStack.isSameItemSameComponents(t, stack)) return ItemStack.EMPTY;
            if (t.isEmpty() && free < 0) free = i;
        }
        if (free >= 0) setTarget(free, stack);
        return ItemStack.EMPTY;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (logic == null || player == null || --syncTimer > 0) return;
        syncTimer = SYNC_INTERVAL;
        sync();
    }

    /** Sends every entry's amounts if they changed. */
    public void sync() {
        if (logic == null || player == null || player.level() == null) return;
        List<EntryView> views = logic.views(networkOf());
        if (views.equals(sent)) return;
        sent = new ArrayList<>(views);
        PacketDistributor.sendToPlayer(player, new InterfaceStatePayload(containerId, views));
    }

    private dev.ironvault.network.@Nullable StorageNetwork networkOf() {
        return logic == null ? null : logic.network();
    }

    @Override
    public boolean stillValid(Player player) {
        return valid.test(player);
    }
}
