package dev.ironvault.menu;

import dev.ironvault.packet.FluidEntry;
import dev.ironvault.packet.GridContentsPayload;
import dev.ironvault.packet.GridUpdate;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * Keeps an open terminal's client up to date without resending everything, as AE2 does. The server side remembers what
 * the client has. Each item gets a number the first time it is sent, with its full data; after that a change sends just
 * the number and the new amount, so items with a lot of data on them (books, filled shulker boxes) cost a few bytes per
 * change. An update holds at most about {@link #MAX_BYTES}: a network full of such items loads over a few ticks instead
 * of in one huge burst. The client side ({@link Contents}) applies the updates.
 */
public final class GridSync {
    /** About how much one update may hold; the rest follows on the next tick. One item bigger than this still goes. */
    public static final int MAX_BYTES = 512 * 1024;
    /** Entries in one update at most. */
    public static final int MAX_ENTRIES = 32_767;
    /** What an entry costs besides an item's data: its number, its amount and a flag. */
    private static final int ENTRY_BYTES = 16;

    private final Map<ItemResource, Long> items = new HashMap<>();
    private final Map<ItemResource, Integer> serials = new HashMap<>();
    private final Map<FluidResource, Long> fluids = new HashMap<>();
    private final Map<dev.ironvault.storage.ChemicalResource, Long> chemicals = new HashMap<>();
    private Set<Resource> craftables = Set.of();
    private int nextSerial = 1;
    private boolean sentAny;
    private boolean connected;
    private boolean powered;
    private boolean storage;
    private boolean more;
    private @Nullable RegistryFriendlyByteBuf scratch;

    /** Whether the last update left changes still to send (send another next tick). */
    public boolean hasMore() {
        return more;
    }

    /** The next update for the client, or null when it is already up to date. */
    public @Nullable GridContentsPayload next(int containerId, boolean connected, boolean powered, boolean storage,
                                              Map<ItemResource, Long> snapshot, Map<FluidResource, Long> fluidSnapshot,
                                              Set<? extends Resource> craftables, RegistryAccess registries) {
        return next(containerId, connected, powered, storage, snapshot, fluidSnapshot, Map.of(), craftables, registries);
    }

    /** The same, with the network's Mekanism chemicals. */
    public @Nullable GridContentsPayload next(int containerId, boolean connected, boolean powered, boolean storage,
                                              Map<ItemResource, Long> snapshot, Map<FluidResource, Long> fluidSnapshot,
                                              Map<dev.ironvault.storage.ChemicalResource, Long> chemicalSnapshot,
                                              Set<? extends Resource> craftables, RegistryAccess registries) {
        return next(containerId, connected, powered, storage, snapshot, null, fluidSnapshot, chemicalSnapshot, craftables, registries);
    }

    /**
     * The same, told which items changed since the last update that went out whole ({@code changedItems}, or null to
     * compare every item): a network with thousands of kinds is then compared only where it changed.
     */
    public @Nullable GridContentsPayload next(int containerId, boolean connected, boolean powered, boolean storage,
                                              Map<ItemResource, Long> snapshot, @Nullable Set<ItemResource> changedItems,
                                              Map<FluidResource, Long> fluidSnapshot,
                                              Map<dev.ironvault.storage.ChemicalResource, Long> chemicalSnapshot,
                                              Set<? extends Resource> craftables, RegistryAccess registries) {
        more = false;
        List<GridUpdate> changes = changedItems != null && sentAny ? itemChangesOf(snapshot, changedItems, registries) : itemChanges(snapshot, registries);
        List<FluidEntry> fluidChanges = fluidChanges(fluidSnapshot);
        List<dev.ironvault.packet.ChemicalEntry> chemicalChanges = chemicalChanges(chemicalSnapshot);
        boolean craftablesChanged = !craftables.equals(this.craftables);
        boolean flagsChanged = connected != this.connected || powered != this.powered || storage != this.storage;
        boolean full = !sentAny;
        if (!full && changes.isEmpty() && fluidChanges.isEmpty() && chemicalChanges.isEmpty() && !craftablesChanged && !flagsChanged) return null;
        if (craftablesChanged) this.craftables = new HashSet<>(craftables);
        this.connected = connected;
        this.powered = powered;
        this.storage = storage;
        sentAny = true;
        return new GridContentsPayload(containerId, full, connected, powered, storage, changes, fluidChanges, chemicalChanges,
                full || craftablesChanged ? Optional.of(new ArrayList<>(craftables)) : Optional.empty());
    }

    /** Items whose amount differs from what the client has, numbered; the client is then taken to have them. */
    private List<GridUpdate> itemChanges(Map<ItemResource, Long> now, RegistryAccess registries) {
        List<GridUpdate> out = new ArrayList<>();
        int bytes = 0;
        for (Map.Entry<ItemResource, Long> e : now.entrySet()) {
            ItemResource res = e.getKey();
            Long amount = e.getValue();
            if (amount == null || amount <= 0 || amount.equals(items.get(res))) continue;
            Integer serial = serials.get(res);
            int cost = ENTRY_BYTES + (serial == null ? size(res, registries) : 0);
            if (!out.isEmpty() && (bytes + cost > MAX_BYTES || out.size() >= MAX_ENTRIES)) {
                more = true;
                return out;
            }
            if (serial == null) {
                serial = nextSerial++;
                serials.put(res, serial);
                out.add(new GridUpdate(serial, Optional.of(res), amount));
            } else {
                out.add(new GridUpdate(serial, Optional.empty(), amount));
            }
            items.put(res, amount);
            bytes += cost;
        }
        List<ItemResource> gone = new ArrayList<>();
        for (ItemResource res : items.keySet()) if (!now.containsKey(res)) gone.add(res);
        for (ItemResource res : gone) {
            if (!out.isEmpty() && (bytes + ENTRY_BYTES > MAX_BYTES || out.size() >= MAX_ENTRIES)) {
                more = true;
                return out;
            }
            items.remove(res);
            Integer serial = serials.remove(res);
            if (serial != null) out.add(new GridUpdate(serial, Optional.empty(), 0));
            bytes += ENTRY_BYTES;
        }
        return out;
    }

    /** Like {@link #itemChanges}, looking only at the items that changed. */
    private List<GridUpdate> itemChangesOf(Map<ItemResource, Long> now, Set<ItemResource> changed, RegistryAccess registries) {
        List<GridUpdate> out = new ArrayList<>();
        int bytes = 0;
        for (ItemResource res : changed) {
            Long amount = now.get(res);
            if (amount == null || amount <= 0) {
                if (!items.containsKey(res)) continue;
                if (!out.isEmpty() && (bytes + ENTRY_BYTES > MAX_BYTES || out.size() >= MAX_ENTRIES)) {
                    more = true;
                    return out;
                }
                items.remove(res);
                Integer serial = serials.remove(res);
                if (serial != null) out.add(new GridUpdate(serial, Optional.empty(), 0));
                bytes += ENTRY_BYTES;
                continue;
            }
            if (amount.equals(items.get(res))) continue;
            Integer serial = serials.get(res);
            int cost = ENTRY_BYTES + (serial == null ? size(res, registries) : 0);
            if (!out.isEmpty() && (bytes + cost > MAX_BYTES || out.size() >= MAX_ENTRIES)) {
                more = true;
                return out;
            }
            if (serial == null) {
                serial = nextSerial++;
                serials.put(res, serial);
                out.add(new GridUpdate(serial, Optional.of(res), amount));
            } else {
                out.add(new GridUpdate(serial, Optional.empty(), amount));
            }
            items.put(res, amount);
            bytes += cost;
        }
        return out;
    }

    /** How many bytes an item's data takes on the wire. */
    private int size(ItemResource res, RegistryAccess registries) {
        if (scratch == null) scratch = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        scratch.clear();
        ItemResource.STREAM_CODEC.encode(scratch, res);
        return scratch.writerIndex();
    }

    /** Fluids whose amount changed (0 for gone). There are few kinds of fluid, so they go whole. */
    private List<FluidEntry> fluidChanges(Map<FluidResource, Long> now) {
        List<FluidEntry> out = new ArrayList<>();
        for (Map.Entry<FluidResource, Long> e : now.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0 || e.getValue().equals(fluids.get(e.getKey()))) continue;
            if (out.size() >= MAX_ENTRIES) {
                more = true;
                return out;
            }
            out.add(new FluidEntry(e.getKey(), e.getValue()));
            fluids.put(e.getKey(), e.getValue());
        }
        List<FluidResource> gone = new ArrayList<>();
        for (FluidResource res : fluids.keySet()) if (!now.containsKey(res)) gone.add(res);
        for (FluidResource res : gone) {
            fluids.remove(res);
            out.add(new FluidEntry(res, 0));
        }
        return out;
    }

    /** Chemicals whose amount changed (0 for gone); they go whole, like fluids. */
    private List<dev.ironvault.packet.ChemicalEntry> chemicalChanges(Map<dev.ironvault.storage.ChemicalResource, Long> now) {
        List<dev.ironvault.packet.ChemicalEntry> out = new ArrayList<>();
        for (Map.Entry<dev.ironvault.storage.ChemicalResource, Long> e : now.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0 || e.getValue().equals(chemicals.get(e.getKey()))) continue;
            out.add(new dev.ironvault.packet.ChemicalEntry(e.getKey(), e.getValue()));
            chemicals.put(e.getKey(), e.getValue());
        }
        List<dev.ironvault.storage.ChemicalResource> gone = new ArrayList<>();
        for (dev.ironvault.storage.ChemicalResource res : chemicals.keySet()) if (!now.containsKey(res)) gone.add(res);
        for (dev.ironvault.storage.ChemicalResource res : gone) {
            chemicals.remove(res);
            out.add(new dev.ironvault.packet.ChemicalEntry(res, 0));
        }
        return out;
    }

    /** The client's copy of a network's contents, built from the updates. */
    public static final class Contents {
        private final Map<ItemResource, Long> items = new LinkedHashMap<>();
        private final Map<Integer, ItemResource> bySerial = new HashMap<>();
        private final Map<FluidResource, Long> fluids = new LinkedHashMap<>();
        private final Map<dev.ironvault.storage.ChemicalResource, Long> chemicals = new LinkedHashMap<>();
        private Set<Resource> craftables = Set.of();

        public void apply(GridContentsPayload update) {
            if (update.full()) {
                items.clear();
                bySerial.clear();
                fluids.clear();
                chemicals.clear();
            }
            for (GridUpdate u : update.entries()) {
                u.resource().ifPresent(res -> bySerial.put(u.serial(), res));
                ItemResource res = bySerial.get(u.serial());
                if (res == null) continue;
                if (u.amount() <= 0) {
                    items.remove(res);
                    bySerial.remove(u.serial());
                } else {
                    items.put(res, u.amount());
                }
            }
            for (FluidEntry e : update.fluids()) {
                if (e.amount() <= 0) fluids.remove(e.resource());
                else fluids.put(e.resource(), e.amount());
            }
            for (dev.ironvault.packet.ChemicalEntry e : update.chemicals()) {
                if (e.amount() <= 0) chemicals.remove(e.resource());
                else chemicals.put(e.resource(), e.amount());
            }
            update.craftables().ifPresent(list -> craftables = new HashSet<>(list));
        }

        public Map<ItemResource, Long> items() {
            return items;
        }

        public Map<FluidResource, Long> fluids() {
            return fluids;
        }

        public Map<dev.ironvault.storage.ChemicalResource, Long> chemicals() {
            return chemicals;
        }

        /** Items, fluids and chemicals the network can craft. */
        public Set<Resource> craftables() {
            return craftables;
        }
    }
}
