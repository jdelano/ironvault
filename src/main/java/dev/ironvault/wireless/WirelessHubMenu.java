package dev.ironvault.wireless;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.UpgradeSlot;
import dev.ironvault.setup.ModMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** A Wireless Hub's upgrade slots and its list of clients (as they were when the screen opened). */
public class WirelessHubMenu extends AbstractContainerMenu {
    /** Wider than a chest, so "Advanced Wireless Hub" and a client's place fit. */
    public static final int WIDTH = 200;
    public static final int UPGRADE_X = (WIDTH - 4 * 18) / 2 + 1;
    public static final int UPGRADE_Y = 22;
    public static final int INVENTORY_X = (WIDTH - 9 * 18) / 2 + 1;
    public static final int INVENTORY_Y = 152;

    /**
     * One linked client: where it is, whether it is an Advanced Client, whether its area is loaded, and how
     * many chunks it keeps loaded.
     */
    public record Entry(GlobalPos pos, boolean advanced, boolean loaded, int chunks) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                GlobalPos.STREAM_CODEC, Entry::pos, ByteBufCodecs.BOOL, Entry::advanced, ByteBufCodecs.BOOL, Entry::loaded,
                ByteBufCodecs.VAR_INT, Entry::chunks, Entry::new);
    }

    private final Container upgrades;
    private final @Nullable WirelessHubBlockEntity hub;
    private final GlobalPos hubPos;
    private final boolean advanced;
    private final int chunks;
    private final List<Entry> entries;

    public WirelessHubMenu(int id, Inventory inventory, Container upgrades, @Nullable WirelessHubBlockEntity hub, GlobalPos hubPos,
                           boolean advanced, int chunks, List<Entry> entries) {
        super(ModMenus.WIRELESS_HUB.get(), id);
        this.upgrades = upgrades;
        this.hub = hub;
        this.hubPos = hubPos;
        this.advanced = advanced;
        this.chunks = chunks;
        this.entries = new ArrayList<>(entries);
        for (int i = 0; i < UpgradeItem.SLOTS; i++) {
            addSlot(new UpgradeSlot(upgrades, i, UPGRADE_X + i * 18, UPGRADE_Y, UpgradeItem.Type::forHub));
        }
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    public static List<Entry> entries(WirelessHubBlockEntity hub) {
        List<Entry> list = new ArrayList<>();
        for (GlobalPos pos : hub.clients()) {
            WirelessClientBlockEntity client = hub.clientAt(pos);
            list.add(new Entry(pos, client != null && client.isAdvanced(), client != null, client != null ? client.chunkLoader().count() : 0));
        }
        return list;
    }

    public static void write(RegistryFriendlyByteBuf buf, WirelessHubBlockEntity hub, List<Entry> entries) {
        GlobalPos.STREAM_CODEC.encode(buf, hub.globalPos());
        buf.writeBoolean(hub.isAdvanced());
        buf.writeVarInt(hub.chunkLoader().count());
        Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, entries);
    }

    public static WirelessHubMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        GlobalPos pos = GlobalPos.STREAM_CODEC.decode(buf);
        boolean advanced = buf.readBoolean();
        int chunks = buf.readVarInt();
        List<Entry> entries = Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf);
        return new WirelessHubMenu(id, inventory, new SimpleContainer(UpgradeItem.SLOTS), null, pos, advanced, chunks, entries);
    }

    public Container upgrades() {
        return upgrades;
    }

    public GlobalPos hubPos() {
        return hubPos;
    }

    public boolean advanced() {
        return advanced;
    }

    /** How many chunks the hub kept loaded when the screen opened. */
    public int chunks() {
        return chunks;
    }

    public List<Entry> entries() {
        return entries;
    }

    /** Button n unlinks the n-th client in the list. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= entries.size()) return false;
        Entry entry = entries.remove(id);
        if (hub != null) hub.unlink(entry.pos());
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (slotIndex < UpgradeItem.SLOTS) {
            moveItemStackTo(stack, UpgradeItem.SLOTS, UpgradeItem.SLOTS + 36, true);
        } else if (stack.getItem() instanceof UpgradeItem) {
            UpgradeSlot.distribute(stack, slots, 0, UpgradeItem.SLOTS);
        }
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return hub == null || hub.stillValid(player);
    }
}
