package dev.ironvault.security;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.Ironvault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * Who trusts whom, for the whole world, and how far: a player's trusted players may use the networks that player
 * has locked with a Network Lock. A {@link Role#USER} may use their terminals (put items in, take them out, craft);
 * an {@link Role#ADMIN} may also build onto them, take them apart and change their devices. Player names are
 * remembered for the screens.
 */
public class TrustData extends SavedData {
    /** How far a trusted player may go. */
    public enum Role implements StringRepresentable {
        USER, ADMIN;

        public static final Codec<Role> CODEC = StringRepresentable.fromEnum(Role::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Role other() {
            return this == USER ? ADMIN : USER;
        }
    }

    private record Member(UUID id, Role role) {
        static final Codec<Member> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Member::id),
                Role.CODEC.optionalFieldOf("role", Role.USER).forGetter(Member::role)).apply(i, Member::new));
    }

    private static final Codec<TrustData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Member.CODEC.listOf()).optionalFieldOf("members", Map.of()).forGetter(TrustData::saveMembers),
            // Test builds of 0.6 kept one list with no roles: everyone on it could do everything
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC.listOf()).optionalFieldOf("trust", Map.of()).forGetter(d -> Map.of()),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).optionalFieldOf("names", Map.of()).forGetter(d -> d.names)
    ).apply(i, TrustData::new));

    public static final SavedDataType<TrustData> TYPE = new SavedDataType<>(Ironvault.id("trust"), TrustData::new, CODEC);

    /** Most players one player can trust. */
    public static final int MAX_TRUSTED = 64;

    private final Map<UUID, LinkedHashMap<UUID, Role>> trust = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();

    public TrustData() {
    }

    private TrustData(Map<UUID, List<Member>> members, Map<UUID, List<UUID>> legacy, Map<UUID, String> names) {
        legacy.forEach((owner, list) -> {
            for (UUID id : list) trust.computeIfAbsent(owner, k -> new LinkedHashMap<>()).put(id, Role.ADMIN);
        });
        members.forEach((owner, list) -> {
            for (Member m : list) trust.computeIfAbsent(owner, k -> new LinkedHashMap<>()).put(m.id(), m.role());
        });
        this.names.putAll(names);
    }

    private Map<UUID, List<Member>> saveMembers() {
        Map<UUID, List<Member>> map = new HashMap<>();
        trust.forEach((owner, roles) -> {
            if (roles.isEmpty()) return;
            List<Member> list = new ArrayList<>();
            roles.forEach((id, role) -> list.add(new Member(id, role)));
            map.put(owner, list);
        });
        return map;
    }

    public static TrustData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** How far {@code owner} trusts {@code player}: null for not at all (everyone is their own admin). */
    public @Nullable Role role(UUID owner, UUID player) {
        if (owner.equals(player)) return Role.ADMIN;
        Map<UUID, Role> roles = trust.get(owner);
        return roles == null ? null : roles.get(player);
    }

    /** Whether {@code owner} trusts {@code player} at all. */
    public boolean trusts(UUID owner, UUID player) {
        return role(owner, player) != null;
    }

    /** The players {@code owner} trusts, in the order they were added. */
    public List<UUID> trusted(UUID owner) {
        Map<UUID, Role> roles = trust.get(owner);
        return roles == null ? List.of() : List.copyOf(roles.keySet());
    }

    /**
     * Trusts {@code player} with {@code role}, or changes the role of someone already trusted. Returns false if
     * nothing changed (already trusted with that role, or the list is full).
     */
    public boolean trust(UUID owner, UUID player, Role role) {
        if (owner.equals(player)) return false;
        LinkedHashMap<UUID, Role> roles = trust.computeIfAbsent(owner, k -> new LinkedHashMap<>());
        Role before = roles.get(player);
        if (before == role || (before == null && roles.size() >= MAX_TRUSTED)) return false;
        roles.put(player, role);
        setDirty();
        return true;
    }

    public boolean untrust(UUID owner, UUID player) {
        Map<UUID, Role> roles = trust.get(owner);
        if (roles == null || roles.remove(player) == null) return false;
        setDirty();
        return true;
    }

    public void rememberName(UUID player, String name) {
        if (!name.equals(names.put(player, name))) setDirty();
    }

    /** A player's name: as last seen here, or from the server's profile cache, or a short id. */
    public String name(MinecraftServer server, UUID player) {
        String known = names.get(player);
        if (known != null) return known;
        return server.services().nameToIdCache().get(player).map(NameAndId::name)
                .orElse(player.toString().substring(0, 8));
    }

    public List<String> names(MinecraftServer server, List<UUID> players) {
        List<String> list = new ArrayList<>(players.size());
        for (UUID id : players) list.add(name(server, id));
        return list;
    }
}
