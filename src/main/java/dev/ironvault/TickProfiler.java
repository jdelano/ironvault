package dev.ironvault;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;

/**
 * Times Iron Vault's work in the running game, for the benchmark game test: each block's ticker (by block), each cable
 * part (by part type), and named sections inside them (network power, gathering storages, terminal syncs...). Off unless
 * a benchmark turns it on; while off it costs one boolean check per tick of each block.
 */
public final class TickProfiler {
    private static boolean enabled;
    /** Per key (a Block, a PartType, or a section name): total nanoseconds and calls. */
    private static final Map<Object, long[]> STATS = new LinkedHashMap<>();

    private TickProfiler() {
    }

    public static boolean enabled() {
        return enabled;
    }

    /** Clears the totals and starts timing. */
    public static void start() {
        STATS.clear();
        WORST.clear();
        current = new LinkedHashMap<>();
        pending = new LinkedHashMap<>();
        skip = 3;
        enabled = true;
    }

    /** Stops timing. @return the totals: nanoseconds and calls per key. */
    public static Map<Object, long[]> stop() {
        enabled = false;
        Map<Object, long[]> copy = new LinkedHashMap<>();
        STATS.forEach((k, v) -> copy.put(k, v.clone()));
        return copy;
    }

    /** A start time to hand to {@link #end}, or 0 while off. */
    public static long begin() {
        return enabled ? System.nanoTime() : 0L;
    }

    public static void end(Object key, long begin) {
        if (begin != 0L) add(key, System.nanoTime() - begin);
    }

    /**
     * Java garbage collection since the last call, kept with Iron Vault's times in the slowest ticks (not in the totals):
     * a collection pauses whatever code is running, and shows up as that code's time.
     */
    public static void noteGc(long millis) {
        if (enabled && millis > 0) current.merge("Java garbage collection (pausing everything)", millis * 1_000_000, Long::sum);
    }

    /** Counts {@code n} things under {@code key}, with no time (shown as its calls a tick). */
    public static void count(Object key, int n) {
        if (!enabled) return;
        STATS.computeIfAbsent(key, k -> new long[2])[1] += n;
    }

    private static void add(Object key, long nanos) {
        long[] s = STATS.computeIfAbsent(key, k -> new long[2]);
        s[0] += nanos;
        s[1]++;
        current.merge(key, nanos, Long::sum);
    }

    /** This tick's times per key, the last tick's (waiting for its duration), and the worst ticks seen. */
    private static Map<Object, Long> current = new LinkedHashMap<>();
    private static Map<Object, Long> pending = new LinkedHashMap<>();
    private static final java.util.List<Worst> WORST = new java.util.ArrayList<>();
    private static int skip;

    /** One of the slowest server ticks: how long it took and what Iron Vault spent in it. */
    public record Worst(long tickNanos, Map<Object, Long> spent) {
    }

    /**
     * Called once a tick with the duration of the tick before: that tick's times are kept if it was among the five
     * slowest.
     */
    public static void tickBoundary(long previousTickNanos) {
        if (!enabled) return;
        // The first ticks after starting carry the cost of starting (a flight recording): not counted
        if (skip > 0) {
            skip--;
            pending = current;
            current = new LinkedHashMap<>();
            return;
        }
        if (!pending.isEmpty() || previousTickNanos > 0) {
            WORST.add(new Worst(previousTickNanos, pending));
            WORST.sort((a, b) -> Long.compare(b.tickNanos(), a.tickNanos()));
            while (WORST.size() > 5) WORST.removeLast();
        }
        pending = current;
        current = new LinkedHashMap<>();
    }

    /** The slowest ticks since {@link #start}, slowest first. */
    public static java.util.List<Worst> worst() {
        return java.util.List.copyOf(WORST);
    }

    /** A block's server ticker, timed under the block while profiling. */
    public static <T extends BlockEntity> BlockEntityTicker<T> wrap(BlockEntityTicker<T> ticker) {
        return (level, pos, state, be) -> {
            if (!enabled) {
                ticker.tick(level, pos, state, be);
                return;
            }
            long t = System.nanoTime();
            ticker.tick(level, pos, state, be);
            add(state.getBlock(), System.nanoTime() - t);
        };
    }
}
