package dev.ironvault.block.entity;

import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Exports only the items placed in its filter. An empty filter exports nothing. */
public class ExporterBlockEntity extends TransferBlockEntity {
    public ExporterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.EXPORTER.get(), pos, state, true);
    }

    @Override
    public boolean isImporter() {
        return false;
    }

    @Override
    public boolean matchesFilter(ItemResource resource) {
        return true;
    }

    @Override
    protected boolean transfer(StorageNetwork network, ResourceHandler<ItemResource> target) {
        if (isFilterEmpty()) return false;
        int budget = itemsPerTransfer();
        boolean moved = false;
        Map<ItemResource, Long> stock = network.snapshot();
        for (int i = 0; i < FILTER_SLOTS && budget > 0; i++) {
            ItemStack f = filter.getItem(i);
            if (f.isEmpty()) continue;
            // Every stored variant of the filtered item (e.g. differently enchanted books) qualifies.
            for (ItemResource res : stock.keySet()) {
                if (budget <= 0) break;
                if (!res.is(f.getItem())) continue;
                int accepted;
                try (Transaction sim = Transaction.openRoot()) {
                    accepted = target.insert(res, budget, sim); // not committed: simulation only
                }
                if (accepted <= 0) continue;
                int taken = (int) network.extract(res, accepted, false);
                if (taken <= 0) continue;
                int inserted;
                try (Transaction tx = Transaction.openRoot()) {
                    inserted = target.insert(res, taken, tx);
                    tx.commit();
                }
                if (inserted < taken) network.insert(res, taken - inserted, false);
                budget -= inserted;
                moved |= inserted > 0;
            }
        }
        return moved;
    }
}
