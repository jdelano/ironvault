package dev.ironvault.crafting;

import net.neoforged.neoforge.transfer.resource.Resource;
import dev.ironvault.network.StorageNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Crafting for devices with an Autocrafting Card (the Block Breaker and the Advanced Interface): each device asks
 * for one job at a time, identified by its {@link CraftingJob.Source}, and the result goes to storage as usual.
 */
public final class CardCrafting {
    /** Source rows: Block Breakers use this plus their side, Interfaces this plus their slot. */
    public static final int BREAKER_ROW = 2000;
    public static final int INTERFACE_ROW = 3000;

    private CardCrafting() {
    }

    /** Whether a job this device asked for is still running. */
    public static boolean running(StorageNetwork network, CraftingJob.Source source) {
        for (AutocrafterBlockEntity crafter : network.autocrafters()) {
            for (CraftingJob job : crafter.jobs()) {
                if (source.equals(job.source())) return true;
            }
        }
        return false;
    }

    /** Whether any job asked for by a device at {@code source}'s position with a row in {@code [from, from + count)} is running. */
    public static boolean anyRunning(StorageNetwork network, CraftingJob.Source source, int count) {
        for (AutocrafterBlockEntity crafter : network.autocrafters()) {
            for (CraftingJob job : crafter.jobs()) {
                CraftingJob.Source s = job.source();
                if (s != null && s.pos().equals(source.pos()) && s.row() >= source.row() && s.row() < source.row() + count) return true;
            }
        }
        return false;
    }

    /**
     * Asks the network's Autocrafters for {@code amount} of {@code item}, also using {@code extra} (a pattern the device
     * holds itself) if given. Returns {@link JobRequesterBlockEntity#STATUS_CRAFTING} if a job started, or why not.
     */
    public static int request(StorageNetwork network, CraftingJob.Source source, Resource item, int amount, @Nullable PatternData extra) {
        Map<Resource, List<PatternData>> patterns = network.patterns();
        if (extra != null) {
            // The network's patterns are shared and kept: add the device's own to a copy
            patterns = new java.util.HashMap<>(patterns);
            List<PatternData> list = new ArrayList<>(patterns.getOrDefault(extra.mainOutput(), List.of()));
            if (!list.contains(extra)) list.addFirst(extra);
            patterns.put(extra.mainOutput(), list);
        }
        if (!patterns.containsKey(item)) return JobRequesterBlockEntity.STATUS_NO_PATTERN;
        return JobRequesterBlockEntity.request(network, source, item, amount, 0, network.resourceStock(), patterns);
    }
}
