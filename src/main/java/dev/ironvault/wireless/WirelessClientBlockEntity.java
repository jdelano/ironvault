package dev.ironvault.wireless;

import dev.ironvault.network.NetworkLink;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.setup.ModBlockEntities;
import dev.ironvault.setup.ModBlocks;
import dev.ironvault.setup.ModComponents;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A remote network's end of a wireless link: joins its network to a Wireless Hub's, as if by cable. A Wireless
 * Client only joins a hub in its own dimension; an Advanced Client joins an Advanced Hub anywhere, and keeps
 * its network's chunks loaded while it is linked.
 */
public class WirelessClientBlockEntity extends BlockEntity implements PowerConsumer, NetworkLink {
    private static final int CHECK_INTERVAL = 20;

    /** What a client's link is doing, for its status message and the hub's screen. */
    public enum Status {
        NOT_LINKED(ChatFormatting.YELLOW), HUB_NOT_LOADED(ChatFormatting.YELLOW), NO_HUB(ChatFormatting.RED),
        HUB_FULL(ChatFormatting.YELLOW), OTHER_DIMENSION(ChatFormatting.RED), OUT_OF_RANGE(ChatFormatting.RED),
        CONNECTED(ChatFormatting.GREEN);

        public final ChatFormatting color;

        Status(ChatFormatting color) {
            this.color = color;
        }

        public String key() {
            return "status.ironvault.wireless." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private @Nullable GlobalPos hub;
    /** Advanced Client only: keeps the chunks of this end of the network loaded. */
    private final WirelessChunkLoader chunkLoader = new WirelessChunkLoader();

    public WirelessClientBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WIRELESS_CLIENT.get(), pos, state);
    }

    public boolean isAdvanced() {
        return getBlockState().is(ModBlocks.ADVANCED_WIRELESS_CLIENT.get());
    }

    public WirelessChunkLoader chunkLoader() {
        return chunkLoader;
    }

    public @Nullable GlobalPos hub() {
        return hub;
    }

    public GlobalPos globalPos() {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    /** Links to a hub (or unlinks, with null), leaving the old hub's list. */
    public void setHub(@Nullable GlobalPos newHub) {
        if (java.util.Objects.equals(hub, newHub)) return;
        WirelessHubBlockEntity old = hubEntity();
        if (old != null) old.removeClient(globalPos());
        hub = newHub;
        setChanged();
        chunkLoader.markDirty();
        if (level != null) NetworkManager.invalidate(level);
        register();
    }

    /** The linked hub, if its area is loaded and it is still there. */
    public @Nullable WirelessHubBlockEntity hubEntity() {
        if (hub == null || !(level instanceof ServerLevel serverLevel)) return null;
        ServerLevel at = serverLevel.getServer().getLevel(hub.dimension());
        if (at == null || !at.isLoaded(hub.pos())) return null;
        return at.getBlockEntity(hub.pos()) instanceof WirelessHubBlockEntity h ? h : null;
    }

    /** Joins the hub's list if the hub is loaded; drops the link if the hub has unlinked this client. */
    void register() {
        WirelessHubBlockEntity h = hubEntity();
        if (h == null) return;
        GlobalPos self = globalPos();
        if (h.takeRevoked(self)) {
            hub = null;
            setChanged();
            chunkLoader.markDirty();
            NetworkManager.invalidate(level);
        } else if (!h.lists(self)) {
            h.addClient(self);
        }
    }

    public Status status() {
        if (hub == null) return Status.NOT_LINKED;
        ServerLevel server = (ServerLevel) level;
        ServerLevel at = server.getServer().getLevel(hub.dimension());
        if (at == null) return Status.NO_HUB;
        if (!at.isLoaded(hub.pos())) return Status.HUB_NOT_LOADED;
        WirelessHubBlockEntity h = hubEntity();
        if (h == null) return Status.NO_HUB;
        if (!h.admits(globalPos())) return Status.HUB_FULL;
        if (!h.reaches(this)) return at == level ? Status.OUT_OF_RANGE : Status.OTHER_DIMENSION;
        return Status.CONNECTED;
    }

    /** One line describing the link, for the client's status message. */
    public Component describe() {
        Status status = status();
        Component state = Component.translatable(status.key()).withStyle(status.color);
        if (hub == null) return state;
        if (chunkLoader.count() == 1) {
            return Component.translatable("message.ironvault.wireless_client.status_chunk", WirelessClientItem.where(hub), state);
        }
        if (chunkLoader.count() > 1) {
            return Component.translatable("message.ironvault.wireless_client.status_chunks", WirelessClientItem.where(hub), state,
                    chunkLoader.count());
        }
        return Component.translatable("message.ironvault.wireless_client.status", WirelessClientItem.where(hub), state);
    }

    @Override
    public void linkedBlocks(BiConsumer<ServerLevel, BlockPos> out) {
        WirelessHubBlockEntity h = hubEntity();
        if (h != null && h.admits(globalPos()) && h.reaches(this)) out.accept((ServerLevel) h.getLevel(), h.getBlockPos());
    }

    void serverTick() {
        if (hub != null && level.getGameTime() % CHECK_INTERVAL == 0) register();
        if (chunkLoader.tick((ServerLevel) level, worldPosition, isAdvanced() && hub != null)) setChanged();
    }

    /** Basic: 2 FE/t; Advanced: 8 FE/t. */
    @Override
    public int energyUpkeep() {
        return isAdvanced() ? 8 : 2;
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
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        WirelessHubBlockEntity h = hubEntity();
        if (h != null) h.removeClient(globalPos());
        if (level instanceof ServerLevel serverLevel) chunkLoader.release(serverLevel, pos);
    }

    // The link travels with the block item, so a client can be picked up and put down elsewhere.
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        hub = components.get(ModComponents.WIRELESS_LINK.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (hub != null) components.set(ModComponents.WIRELESS_LINK.get(), hub);
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("hub");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (hub != null) output.store("hub", GlobalPos.CODEC, hub);
        chunkLoader.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        hub = input.read("hub", GlobalPos.CODEC).orElse(null);
        chunkLoader.load(input);
    }
}
