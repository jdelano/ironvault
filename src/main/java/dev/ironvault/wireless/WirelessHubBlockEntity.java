package dev.ironvault.wireless;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.NetworkLink;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.setup.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The main network's end of a wireless link. Wireless Clients linked to it join its network as if a cable
 * ran between them. It serves 8 clients, 8 more per Link Upgrade; Range Upgrades reach further. A hub and
 * client join only in the same dimension, unless both are advanced: an Advanced Hub reaches Advanced Clients
 * at any distance, in any dimension, and keeps its network's chunks loaded while it has clients.
 */
public class WirelessHubBlockEntity extends BlockEntity implements PowerConsumer, NetworkLink, QuickInsertTarget {
    public static final int BASE_RANGE = 64;
    public static final int RANGE_PER_UPGRADE = 64;
    public static final int BASE_CLIENTS = 8;
    public static final int CLIENTS_PER_UPGRADE = 8;
    /** Most clients a hub keeps track of (those past its capacity wait for a free place). */
    private static final int MAX_LISTED = 256;
    private static final int PRUNE_INTERVAL = 100;

    private final SimpleContainer upgrades = new SimpleContainer(UpgradeItem.SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem u && u.type().forHub();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            WirelessHubBlockEntity.this.setChanged();
            if (level != null) NetworkManager.invalidate(level);
        }
    };

    /** Linked clients in the order they joined; the first {@link #capacity()} are connected. */
    private final List<GlobalPos> clients = new ArrayList<>();
    /** Clients unlinked from this hub's screen while their area was not loaded; they drop the link when they load. */
    private final List<GlobalPos> revoked = new ArrayList<>();
    /** Advanced Hub only: keeps the chunks of this end of the network loaded. */
    private final WirelessChunkLoader chunkLoader = new WirelessChunkLoader();

    public WirelessHubBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WIRELESS_HUB.get(), pos, state);
    }

    public boolean isAdvanced() {
        return getBlockState().is(ModBlocks.ADVANCED_WIRELESS_HUB.get());
    }

    public WirelessChunkLoader chunkLoader() {
        return chunkLoader;
    }

    /** Whether the hub keeps chunks loaded now: an Advanced Hub with at least one client. */
    private boolean loadsChunks() {
        return isAdvanced() && !clients.isEmpty();
    }

    public Container getUpgrades() {
        return upgrades;
    }

    public static int range(Container upgrades) {
        return BASE_RANGE + RANGE_PER_UPGRADE * UpgradeItem.count(upgrades, UpgradeItem.Type.RANGE);
    }

    public static int capacity(Container upgrades) {
        return BASE_CLIENTS + CLIENTS_PER_UPGRADE * UpgradeItem.count(upgrades, UpgradeItem.Type.LINK);
    }

    /** How far the hub reaches a client in its own dimension (Advanced Hub to Advanced Client: no limit). */
    public int range() {
        return range(upgrades);
    }

    public int capacity() {
        return capacity(upgrades);
    }

    public GlobalPos globalPos() {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    public List<GlobalPos> clients() {
        return clients;
    }

    public boolean lists(GlobalPos client) {
        return clients.contains(client);
    }

    /** Whether the client has one of the hub's places (it may still be out of reach). */
    public boolean admits(GlobalPos client) {
        int index = clients.indexOf(client);
        return index >= 0 && index < capacity();
    }

    void addClient(GlobalPos client) {
        if (clients.contains(client) || clients.size() >= MAX_LISTED) return;
        clients.add(client);
        changed();
    }

    void removeClient(GlobalPos client) {
        if (clients.remove(client)) changed();
    }

    /** Unlinks a client from the hub's side. A client that is not loaded forgets the hub when it next loads. */
    public void unlink(GlobalPos client) {
        removeClient(client);
        ServerLevel at = level.getServer().getLevel(client.dimension());
        if (at != null && at.isLoaded(client.pos()) && at.getBlockEntity(client.pos()) instanceof WirelessClientBlockEntity c) {
            c.setHub(null);
        } else if (!revoked.contains(client)) {
            if (revoked.size() >= MAX_LISTED) revoked.removeFirst();
            revoked.add(client);
            setChanged();
        }
    }

    /** Whether the hub has unlinked this client; clears the note, since the client is about to drop the link. */
    boolean takeRevoked(GlobalPos client) {
        if (!revoked.remove(client)) return false;
        setChanged();
        return true;
    }

    private void changed() {
        setChanged();
        chunkLoader.markDirty();
        if (level != null) NetworkManager.invalidate(level);
    }

    /** Whether this hub and a client are close enough (or both advanced) to be joined. */
    public boolean reaches(WirelessClientBlockEntity client) {
        if (isAdvanced() && client.isAdvanced()) return true;
        if (client.getLevel() != level) return false;
        double r = range();
        return worldPosition.distSqr(client.getBlockPos()) <= r * r;
    }

    /** The client's block entity, if its area is loaded. */
    @Nullable WirelessClientBlockEntity clientAt(GlobalPos client) {
        ServerLevel at = level.getServer().getLevel(client.dimension());
        if (at == null || !at.isLoaded(client.pos())) return null;
        return at.getBlockEntity(client.pos()) instanceof WirelessClientBlockEntity c ? c : null;
    }

    @Override
    public void linkedBlocks(BiConsumer<ServerLevel, BlockPos> out) {
        GlobalPos self = globalPos();
        int n = Math.min(capacity(), clients.size());
        for (int i = 0; i < n; i++) {
            WirelessClientBlockEntity client = clientAt(clients.get(i));
            if (client != null && self.equals(client.hub()) && reaches(client)) out.accept((ServerLevel) client.getLevel(), client.getBlockPos());
        }
    }

    void serverTick() {
        if (chunkLoader.tick((ServerLevel) level, worldPosition, loadsChunks())) setChanged();
        if (level.getGameTime() % PRUNE_INTERVAL != 0) return;
        // Forget clients that are loaded but no longer there (broken, or linked elsewhere).
        GlobalPos self = globalPos();
        boolean removed = clients.removeIf(c -> {
            ServerLevel at = level.getServer().getLevel(c.dimension());
            if (at == null) return true;
            if (!at.isLoaded(c.pos())) return false;
            return !(at.getBlockEntity(c.pos()) instanceof WirelessClientBlockEntity client) || !self.equals(client.hub());
        });
        if (removed) changed();
    }

    /** Basic: 4 FE/t plus 1 per Range Upgrade; Advanced: 16 FE/t. Both add 1 FE/t per Link Upgrade. */
    @Override
    public int energyUpkeep() {
        int links = UpgradeItem.count(upgrades, UpgradeItem.Type.LINK);
        return (isAdvanced() ? 16 : 4) + UpgradeItem.count(upgrades, UpgradeItem.Type.RANGE) + links;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) NetworkManager.invalidate(level);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) NetworkManager.invalidate(level);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, upgrades.getItems());
        output.store("clients", GlobalPos.CODEC.listOf(), clients);
        if (!revoked.isEmpty()) output.store("revoked", GlobalPos.CODEC.listOf(), revoked);
        chunkLoader.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input, upgrades.getItems());
        clients.clear();
        clients.addAll(input.read("clients", GlobalPos.CODEC.listOf()).orElse(List.of()));
        revoked.clear();
        revoked.addAll(input.read("revoked", GlobalPos.CODEC.listOf()).orElse(List.of()));
        chunkLoader.load(input);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, upgrades);
        if (level instanceof ServerLevel serverLevel) chunkLoader.release(serverLevel, pos);
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }
    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        return QuickInsertTarget.insertOne(upgrades, stack);
    }

    @Override
    public Component quickInsertName() {
        return getBlockState().getBlock().getName();
    }

}
