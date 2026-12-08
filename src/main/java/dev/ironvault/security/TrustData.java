package dev.ironvault.security;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ironvault.Ironvault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Who trusts whom, for the whole world: a player's trusted players may use, build onto and take apart the
 * networks that player has locked with a Network Lock. Player names are remembered for the screens.
 */
public class TrustData extends SavedData {
    private static final Codec<TrustData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC.listOf()).optionalFieldOf("trust", Map.of()).forGetter(TrustData::saveTrust),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).optionalFieldOf("names", Map.of()).forGetter(d -> d.names)
    ).apply(i, TrustData::new));

    public static final SavedDataType<TrustData> TYPE = new SavedDataType<>(Ironvault.id("trust"), TrustData::new, CODEC);

    /** Most players one player can trust. */
    public static final int MAX_TRUSTED = 64;

    private final Map<UUID, Set<UUID>> trust = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();

    public TrustData() {
    }

    private TrustData(Map<UUID, List<UUID>> trust, Map<UUID, String> names) {
        trust.forEach((owner, list) -> this.trust.put(owner, new LinkedHashSet<>(list)));
        this.names.putAll(names);
    }

    private Map<UUID, List<UUID>> saveTrust() {
        Map<UUID, List<UUID>> map = new HashMap<>();
        trust.forEach((owner, set) -> {
            if (!set.isEmpty()) map.put(owner, List.copyOf(set));
        });
        return map;
    }

    public static TrustData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Whether {@code owner} trusts {@code player} (everyone trusts themselves). */
    public boolean trusts(UUID owner, UUID player) {
        if (owner.equals(player)) return true;
        Set<UUID> set = trust.get(owner);
        return set != null && set.contains(player);
    }

    /** The players {@code owner} trusts, in the order they were added. */
    public List<UUID> trusted(UUID owner) {
        Set<UUID> set = trust.get(owner);
        return set == null ? List.of() : List.copyOf(set);
    }

    /** Returns false if already trusted, or the list is full. */
    public boolean trust(UUID owner, UUID player) {
        if (owner.equals(player)) return false;
        Set<UUID> set = trust.computeIfAbsent(owner, k -> new LinkedHashSet<>());
        if (set.size() >= MAX_TRUSTED || !set.add(player)) return false;
        setDirty();
        return true;
    }

    public boolean untrust(UUID owner, UUID player) {
        Set<UUID> set = trust.get(owner);
        if (set == null || !set.remove(player)) return false;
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
