package dev.ironvault.network;

import dev.ironvault.crafting.StockView;
import java.util.AbstractMap;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * Everything a network stores, as a read-only map that looks each resource up in the network's index when asked:
 * planning a job reads a few amounts out of thousands of kinds, so nothing is copied. Going through every entry (rare)
 * builds the full list once.
 */
final class NetworkStock extends AbstractMap<Resource, Long> implements StockView {
    private final StorageNetwork network;
    private @Nullable Set<Entry<Resource, Long>> entries;

    NetworkStock(StorageNetwork network) {
        this.network = network;
    }

    @Override
    public @Nullable Long get(Object key) {
        if (!(key instanceof Resource r)) return null;
        long amount = network.countAny(r);
        return amount > 0 ? amount : null;
    }

    @Override
    public boolean containsKey(Object key) {
        return get(key) != null;
    }

    @Override
    public Long getOrDefault(Object key, Long fallback) {
        Long amount = get(key);
        return amount != null ? amount : fallback;
    }

    @Override
    public Set<Entry<Resource, Long>> entrySet() {
        if (entries == null) {
            Map<Resource, Long> all = new HashMap<>(network.itemTotals());
            all.putAll(network.fluidTotals());
            all.putAll(network.chemicalTotals());
            entries = Collections.unmodifiableMap(all).entrySet();
        }
        return entries;
    }

    @Override
    public Collection<ItemResource> itemVariants(Item item) {
        return network.itemVariants(item);
    }
}
