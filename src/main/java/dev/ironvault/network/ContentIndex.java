package dev.ironvault.network;

import dev.ironvault.storage.InventoryStorage;
import dev.ironvault.storage.ResourceInventory;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * What one of a network's storage lists holds, kept up to date as it changes, so that counting, finding where something
 * is and listing everything never visit every storage: a big base can have ten thousand disks.
 * <p>
 * Disks tell the index of every change as it happens ({@link ResourceInventory.Watcher}), so their part is always exact.
 * Other storages (a chest behind a Storage Bus, another mod's cell, an Autocrafter's own storage) can change without the
 * network knowing: the index looks at each of them again every {@link #POLL_TICKS} ticks, a few each tick, and applies
 * what the network itself puts in or takes out of them at once.
 */
final class ContentIndex<R extends Resource> implements ResourceInventory.Watcher<R> {
    /** How often a storage that isn't a disk is looked at again (external changes show within this many ticks). */
    static final int POLL_TICKS = 5;

    private final List<? extends ResourceStorage<R>> storages;
    private final Function<R, Object> base;
    /** Total of each resource. */
    private final Map<R, Long> totals = new HashMap<>();
    /** Which storages (positions in the list) hold some of each resource. */
    private final Map<R, IntSet> holders = new HashMap<>();
    /** Every kind held, by its base (an item, a fluid): an item's variants (enchanted books...) are found without a scan. */
    private final Map<Object, Set<R>> byBase = new HashMap<>();
    /** The position of each disk in the list. */
    private final Map<ResourceInventory<R>, Integer> diskPositions = new IdentityHashMap<>();
    /** Positions of storages that may prefer kinds they hold none of: disks with a filter of their own, voids, cells... */
    private final IntArrayList preferring = new IntArrayList();
    /** For each storage that isn't a disk: its position and what it held when last looked at. */
    private final List<Polled<R>> polled = new ArrayList<>();
    private final Map<Integer, Polled<R>> polledAt = new HashMap<>();
    private boolean released;
    private long pollTick = Long.MIN_VALUE;
    /** Bumped whenever a kind appears or disappears. */
    private long kindsVersion;
    /** Bumped on every change. */
    private long version;

    private static final class Polled<R> {
        final int pos;
        Map<R, Long> held = new HashMap<>();
        /** The game tick it was last looked at. */
        long polledAt;

        Polled(int pos) {
            this.pos = pos;
        }
    }

    ContentIndex(List<? extends ResourceStorage<R>> storages, Function<R, Object> base, long now) {
        this.storages = storages;
        this.base = base;
        for (int pos = 0; pos < storages.size(); pos++) {
            ResourceStorage<R> s = storages.get(pos);
            if (s instanceof InventoryStorage<?> disk) {
                @SuppressWarnings("unchecked") ResourceInventory<R> inv = (ResourceInventory<R>) disk.inventory();
                diskPositions.put(inv, pos);
                if (disk.hasDiskFilter()) preferring.add(pos);
                final int at = pos;
                inv.contents().forEach((r, a) -> add(at, r, a));
                inv.watch(this);
            } else {
                if (s.mayPreferUnheld()) preferring.add(pos);
                Polled<R> p = new Polled<>(pos);
                polled.add(p);
                polledAt.put(pos, p);
                poll(p);
                // Spread over the interval, so a base's storages aren't all looked at on the same tick
                p.polledAt = now - polled.size() % POLL_TICKS;
            }
        }
    }

    /** Stops listening to the disks (the list is being dropped). */
    void release() {
        if (released) return;
        released = true;
        for (ResourceInventory<R> inv : diskPositions.keySet()) inv.unwatch(this);
    }

    // ------------------------------------------------------------------ reading

    long amount(R resource) {
        Long a = totals.get(resource);
        return a == null ? 0 : a;
    }

    Map<R, Long> totals() {
        return Collections.unmodifiableMap(totals);
    }

    /** The kinds held with this base (an item's variants), not to be changed. */
    Set<R> variants(Object base) {
        Set<R> set = byBase.get(base);
        return set == null ? Set.of() : Collections.unmodifiableSet(set);
    }

    /** Positions of the storages holding some of {@code resource}, in no order; empty if none. */
    IntSet holders(R resource) {
        IntSet set = holders.get(resource);
        return set == null ? IntSet.of() : set;
    }

    /** Positions of storages that may prefer kinds they hold none of (see {@link ResourceStorage#mayPreferUnheld}). */
    IntArrayList preferring() {
        return preferring;
    }

    boolean isPolled(int pos) {
        return polledAt.containsKey(pos);
    }

    long kindsVersion() {
        return kindsVersion;
    }

    long version() {
        return version;
    }

    // ------------------------------------------------------------------ keeping up

    /**
     * Looks again at each storage that isn't a disk if it was last looked at {@link #POLL_TICKS} or more ticks ago. Called
     * the first time the network is used in a tick, so what's read is never older than that, however rarely it's used.
     */
    void tick(long now) {
        if (now == pollTick || polled.isEmpty()) return;
        pollTick = now;
        for (int i = 0, n = polled.size(); i < n; i++) {
            Polled<R> p = polled.get(i);
            if (now - p.polledAt >= POLL_TICKS || now < p.polledAt) {
                poll(p);
                p.polledAt = now;
            }
        }
    }

    private void poll(Polled<R> p) {
        Map<R, Long> now = new HashMap<>();
        storages.get(p.pos).collect(now);
        Map<R, Long> before = p.held;
        for (Map.Entry<R, Long> e : now.entrySet()) {
            long was = before.getOrDefault(e.getKey(), 0L);
            if (was != e.getValue()) apply(p.pos, e.getKey(), e.getValue() - was, e.getValue());
        }
        for (Map.Entry<R, Long> e : before.entrySet()) {
            if (!now.containsKey(e.getKey())) apply(p.pos, e.getKey(), -e.getValue(), 0);
        }
        p.held = now;
    }

    /** The network put {@code delta} of a resource into (or took it out of) a storage that isn't a disk. */
    void movedThrough(int pos, R resource, long delta) {
        Polled<R> p = polledAt.get(pos);
        if (p == null || delta == 0) return;
        long now = Math.max(0, p.held.getOrDefault(resource, 0L) + delta);
        if (now > 0) p.held.put(resource, now);
        else p.held.remove(resource);
        apply(pos, resource, delta, now);
    }

    @Override
    public void changed(ResourceInventory<R> inventory, R resource, long delta, long now) {
        Integer pos = diskPositions.get(inventory);
        if (pos != null) apply(pos, resource, delta, now);
    }

    @Override
    public void reset(ResourceInventory<R> inventory) {
        Integer pos = diskPositions.get(inventory);
        if (pos == null) return;
        // An emptied disk: count again each resource it held, across the storages holding it
        List<R> affected = new ArrayList<>();
        for (Map.Entry<R, IntSet> e : holders.entrySet()) if (e.getValue().contains(pos.intValue())) affected.add(e.getKey());
        for (R r : affected) recount(r);
        version++;
    }

    /** How much of a resource the storage at {@code pos} holds, as the index sees it. */
    private long held(int pos, R r) {
        Polled<R> p = polledAt.get(pos);
        if (p != null) return p.held.getOrDefault(r, 0L);
        return storages.get(pos) instanceof InventoryStorage<?> disk ? disk.inventory().amountOf(r) : 0;
    }

    private void recount(R r) {
        long total = 0;
        IntSet hs = holders.get(r);
        if (hs != null) {
            IntSet keep = new IntOpenHashSet();
            for (int pos : hs) {
                long a = held(pos, r);
                if (a > 0) {
                    total += a;
                    keep.add(pos);
                }
            }
            if (keep.isEmpty()) holders.remove(r);
            else holders.put(r, keep);
        }
        setTotal(r, total);
    }

    private void add(int pos, R r, long amount) {
        apply(pos, r, amount, amount);
    }

    private void apply(int pos, R r, long delta, long now) {
        version++;
        long total = totals.getOrDefault(r, 0L) + delta;
        setTotal(r, total);
        if (now > 0) holders.computeIfAbsent(r, k -> new IntOpenHashSet(2)).add(pos);
        else {
            IntSet hs = holders.get(r);
            if (hs != null) {
                hs.remove(pos);
                if (hs.isEmpty()) holders.remove(r);
            }
        }
    }

    // ------------------------------------------------------------------ what changed (for terminals)

    /** How many changes the journal remembers: a terminal further behind compares everything. */
    private static final int JOURNAL = 16_384;
    private final Object[] journal = new Object[JOURNAL];
    /** Changes to totals so far; change {@code n} is in {@code journal[n % JOURNAL]}. */
    private long changes;

    long changeCount() {
        return changes;
    }

    /**
     * The resources whose totals changed after change {@code since}, or null if the journal doesn't reach back that far
     * (compare everything then).
     */
    java.util.@org.jspecify.annotations.Nullable Set<R> changedSince(long since) {
        if (since < 0 || since > changes || changes - since > JOURNAL) return null;
        Set<R> set = new java.util.HashSet<>();
        for (long n = since + 1; n <= changes; n++) {
            @SuppressWarnings("unchecked") R r = (R) journal[(int) (n % JOURNAL)];
            set.add(r);
        }
        return set;
    }

    private void setTotal(R r, long total) {
        changes++;
        journal[(int) (changes % JOURNAL)] = r;
        if (total > 0) {
            if (totals.put(r, total) == null) {
                byBase.computeIfAbsent(base.apply(r), k -> new java.util.HashSet<>()).add(r);
                kindsVersion++;
            }
        } else if (totals.remove(r) != null) {
            Object b = base.apply(r);
            Set<R> set = byBase.get(b);
            if (set != null) {
                set.remove(r);
                if (set.isEmpty()) byBase.remove(b);
            }
            kindsVersion++;
        }
    }
}
