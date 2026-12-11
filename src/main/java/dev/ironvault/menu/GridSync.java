package dev.ironvault.menu;

import dev.ironvault.packet.FluidEntry;
import dev.ironvault.packet.GridContentsPayload;
import dev.ironvault.packet.GridEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Keeps an open terminal's client up to date without resending everything. The server side remembers what the client
 * has been sent and sends only what changed: at most {@link #MAX_ENTRIES} items per update, so a network full of items
 * with a lot of data on them (books, filled shulker boxes) arrives over a few ticks instead of in one huge burst, and
 * items trickling in cost a few bytes each. The client side ({@link Contents}) applies the updates.
 */
public final class GridSync {
    /** Items (and fluids) in one update at most; the rest follow on the next tick. */
    public static final int MAX_ENTRIES = 256;

    private final Map<ItemResource, Long> items = new HashMap<>();
    private final Map<FluidResource, Long> fluids = new HashMap<>();
    private Set<ItemResource> craftables = Set.of();
    private boolean sentAny;
    private boolean connected;
    private boolean powered;
    private boolean storage;
    private boolean more;

    /** Whether the last update left changes still to send (send another next tick). */
    public boolean hasMore() {
        return more;
    }

    /** The next update for the client, or null when it is already up to date. */
    public @Nullable GridContentsPayload next(int containerId, boolean connected, boolean powered, boolean storage,
                                              Map<ItemResource, Long> snapshot, Map<FluidResource, Long> fluidSnapshot,
                                              Set<ItemResource> craftables) {
        more = false;
        List<GridEntry> changes = diff(snapshot, items, GridEntry::new);
        List<FluidEntry> fluidChanges = diff(fluidSnapshot, fluids, FluidEntry::new);
        for (GridEntry e : changes) record(items, e.resource(), e.amount());
        for (FluidEntry e : fluidChanges) record(fluids, e.resource(), e.amount());
        boolean craftablesChanged = !craftables.equals(this.craftables);
        boolean flagsChanged = connected != this.connected || powered != this.powered || storage != this.storage;
        boolean full = !sentAny;
        if (!full && changes.isEmpty() && fluidChanges.isEmpty() && !craftablesChanged && !flagsChanged) return null;
        if (craftablesChanged) this.craftables = new HashSet<>(craftables);
        this.connected = connected;
        this.powered = powered;
        this.storage = storage;
        sentAny = true;
        return new GridContentsPayload(containerId, full, connected, powered, storage, changes, fluidChanges,
                full || craftablesChanged ? Optional.of(new ArrayList<>(craftables)) : Optional.empty());
    }

    /** Up to {@link #MAX_ENTRIES} differences between what the client has and the network: new amounts, or 0 for gone. */
    private <R, E> List<E> diff(Map<R, Long> now, Map<R, Long> sent, java.util.function.BiFunction<R, Long, E> entry) {
        List<E> out = new ArrayList<>();
        for (Map.Entry<R, Long> e : now.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0 || e.getValue().equals(sent.get(e.getKey()))) continue;
            if (out.size() >= MAX_ENTRIES) {
                more = true;
                return out;
            }
            out.add(entry.apply(e.getKey(), e.getValue()));
        }
        for (R gone : sent.keySet()) {
            if (now.containsKey(gone)) continue;
            if (out.size() >= MAX_ENTRIES) {
                more = true;
                return out;
            }
            out.add(entry.apply(gone, 0L));
        }
        return out;
    }

    private static <R> void record(Map<R, Long> sent, R resource, long amount) {
        if (amount <= 0) sent.remove(resource);
        else sent.put(resource, amount);
    }

    /** The client's copy of a network's contents, built from the updates. */
    public static final class Contents {
        private final Map<ItemResource, Long> items = new LinkedHashMap<>();
        private final Map<FluidResource, Long> fluids = new LinkedHashMap<>();
        private Set<ItemResource> craftables = Set.of();

        public void apply(GridContentsPayload update) {
            if (update.full()) {
                items.clear();
                fluids.clear();
            }
            for (GridEntry e : update.entries()) record(items, e.resource(), e.amount());
            for (FluidEntry e : update.fluids()) record(fluids, e.resource(), e.amount());
            update.craftables().ifPresent(list -> craftables = new HashSet<>(list));
        }

        public Map<ItemResource, Long> items() {
            return items;
        }

        public Map<FluidResource, Long> fluids() {
            return fluids;
        }

        public Set<ItemResource> craftables() {
            return craftables;
        }
    }
}
