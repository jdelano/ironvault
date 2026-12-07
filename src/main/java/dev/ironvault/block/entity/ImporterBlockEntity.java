package dev.ironvault.block.entity;

import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Empty filter + blacklist mode (the default) imports everything. */
public class ImporterBlockEntity extends TransferBlockEntity {
    public ImporterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.IMPORTER.get(), pos, state, false);
    }

    @Override
    public boolean isImporter() {
        return true;
    }

    @Override
    protected boolean transfer(StorageNetwork network, ResourceHandler<ItemResource> target) {
        int budget = ITEMS_PER_TRANSFER;
        boolean moved = false;
        for (int slot = 0; slot < target.size() && budget > 0; slot++) {
            ItemResource res = target.getResource(slot);
            if (res.isEmpty() || target.getAmountAsLong(slot) <= 0 || !matchesFilter(res)) continue;
            int want = (int) Math.min(budget, network.insert(res, budget, true));
            if (want <= 0) continue;
            int got;
            try (Transaction tx = Transaction.openRoot()) {
                got = target.extract(slot, res, want, tx);
                tx.commit();
            }
            if (got <= 0) continue;
            long stored = network.insert(res, got, false);
            if (stored < got) {
                // Should not happen (we simulated first); put the rest back rather than lose it.
                try (Transaction tx = Transaction.openRoot()) {
                    target.insert(res, (int) (got - stored), tx);
                    tx.commit();
                }
            }
            budget -= (int) stored;
            moved |= stored > 0;
        }
        return moved;
    }
}
