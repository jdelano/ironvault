package dev.ironvault.security;

import dev.ironvault.menu.TextMenu;
import dev.ironvault.packet.LockStatePayload;
import dev.ironvault.setup.ModMenus;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * A Network Lock's window: who owns it and whom they trust. The owner (or an operator) can add players by
 * name and remove them; the list is the owner's, so it applies to every lock they own.
 */
public class NetworkLockMenu extends AbstractContainerMenu implements TextMenu {
    public static final int FIELD_ADD = 0;

    /** What the window shows; sent when it opens. */
    public record View(String owner, boolean canEdit, boolean enabled, List<String> trusted) {
        static View of(NetworkLockBlockEntity lock, ServerPlayer player) {
            MinecraftServer server = player.level().getServer();
            UUID owner = NetworkAccess.owner(lock);
            TrustData trust = TrustData.get(server);
            boolean canEdit = owner != null && (owner.equals(player.getUUID()) || NetworkAccess.isAdmin(player));
            return new View(owner == null ? "" : trust.name(server, owner), canEdit, NetworkAccess.enabled(),
                    owner == null ? List.of() : trust.names(server, trust.trusted(owner)));
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(owner);
            buf.writeBoolean(canEdit);
            buf.writeBoolean(enabled);
            ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(TrustData.MAX_TRUSTED)).encode(buf, trusted);
        }

        static View read(RegistryFriendlyByteBuf buf) {
            return new View(buf.readUtf(), buf.readBoolean(), buf.readBoolean(),
                    ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(TrustData.MAX_TRUSTED)).decode(buf));
        }
    }

    private final @Nullable NetworkLockBlockEntity lock;
    private final String owner;
    private final boolean canEdit;
    private final boolean enabled;
    private List<String> trusted;

    private NetworkLockMenu(int id, @Nullable NetworkLockBlockEntity lock, View view) {
        super(ModMenus.NETWORK_LOCK.get(), id);
        this.lock = lock;
        this.owner = view.owner();
        this.canEdit = view.canEdit();
        this.enabled = view.enabled();
        this.trusted = new ArrayList<>(view.trusted());
    }

    static NetworkLockMenu server(int id, NetworkLockBlockEntity lock, ServerPlayer player) {
        return new NetworkLockMenu(id, lock, View.of(lock, player));
    }

    public static NetworkLockMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new NetworkLockMenu(id, null, View.read(buf));
    }

    /** The owner's name, or empty if nobody placed the lock. */
    public String owner() {
        return owner;
    }

    public boolean canEdit() {
        return canEdit;
    }

    /** Whether the server has access control on at all. */
    public boolean enabled() {
        return enabled;
    }

    public List<String> trusted() {
        return trusted;
    }

    public void setClientTrusted(List<String> names) {
        trusted = new ArrayList<>(names);
    }

    private @Nullable UUID lockOwner(Player player) {
        if (lock == null || !(player instanceof ServerPlayer sp)) return null;
        UUID id = NetworkAccess.owner(lock);
        if (id == null || !(id.equals(sp.getUUID()) || NetworkAccess.isAdmin(sp))) return null;
        return id;
    }

    /** Button n stops trusting the n-th player in the list. */
    @Override
    public boolean clickMenuButton(Player player, int index) {
        UUID owner = lockOwner(player);
        if (owner == null) return false;
        MinecraftServer server = ((ServerPlayer) player).level().getServer();
        TrustData trust = TrustData.get(server);
        List<UUID> list = trust.trusted(owner);
        if (index < 0 || index >= list.size()) return false;
        trust.untrust(owner, list.get(index));
        send((ServerPlayer) player, owner);
        return true;
    }

    /** The add field: trusts the player with that name (one who has played here, or is known to the server). */
    @Override
    public void setText(Player player, int field, String value) {
        UUID owner = lockOwner(player);
        String name = value.trim();
        if (owner == null || field != FIELD_ADD || name.isEmpty()) return;
        ServerPlayer sp = (ServerPlayer) player;
        MinecraftServer server = sp.level().getServer();
        Optional<NameAndId> found = Optional.ofNullable(server.getPlayerList().getPlayerByName(name)).map(Player::nameAndId)
                .or(() -> server.services().nameToIdCache().get(name));
        if (found.isEmpty()) {
            sp.sendSystemMessage(Component.translatable("message.ironvault.lock.unknown_player", name).withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }
        TrustData trust = TrustData.get(server);
        trust.rememberName(found.get().id(), found.get().name());
        if (found.get().id().equals(owner)) return;
        if (!trust.trust(owner, found.get().id()) && trust.trusted(owner).size() >= TrustData.MAX_TRUSTED) {
            sp.sendSystemMessage(Component.translatable("message.ironvault.lock.full", TrustData.MAX_TRUSTED).withStyle(net.minecraft.ChatFormatting.RED));
        }
        send(sp, owner);
    }

    private void send(ServerPlayer player, UUID owner) {
        MinecraftServer server = player.level().getServer();
        TrustData trust = TrustData.get(server);
        PacketDistributor.sendToPlayer(player, new LockStatePayload(containerId, trust.names(server, trust.trusted(owner))));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return lock == null || lock.stillValid(player);
    }
}
