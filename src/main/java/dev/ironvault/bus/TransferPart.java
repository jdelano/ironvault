package dev.ironvault.bus;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.TransferMenu;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.storage.Fluids;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * Importer (pulls from the faced inventory into the network) or Exporter (pushes filtered items
 * from the network into it). Has a 9-slot filter and 4 upgrade slots. Both also move fluids when
 * the faced block has a tank: a bucket (or other filled container) in the filter lists its fluid.
 */
public class TransferPart extends Part implements MenuProvider, QuickInsertTarget {
    public static final int FILTER_SLOTS = 9;
    private static final int[] INTERVALS = {10, 6, 4, 2, 1};
    public static final int BASE_ITEMS_PER_TRANSFER = 16;
    /** Millibuckets moved per item of transfer budget: 16 items a transfer is 2 buckets. */
    public static final int MB_PER_ITEM = 125;

    public static final int STATUS_OK = 0;
    public static final int STATUS_NO_INVENTORY = 1;
    public static final int STATUS_NO_NETWORK = 2;
    public static final int STATUS_NO_POWER = 3;

    private final boolean importer;
    private final SimpleContainer filter = new SimpleContainer(FILTER_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            TransferPart.this.setChanged();
        }
    };
    private final SimpleContainer upgrades = new SimpleContainer(UpgradeItem.SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof UpgradeItem u && !u.type().forWireless();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            TransferPart.this.setChanged();
        }
    };
    /** True: only filtered items. False: everything except filtered items (Importer only). */
    private boolean whitelist;
    private int cooldown;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return id == 0 ? (whitelist ? 1 : 0) : status();
        }

        @Override
        public void set(int id, int value) {
            if (id != 0) return;
            whitelist = value != 0;
            setChanged();
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public TransferPart(CableBusBlockEntity host, Direction side, boolean importer) {
        super(host, side);
        this.importer = importer;
        this.whitelist = !importer;
    }

    @Override
    public PartType type() {
        return importer ? PartType.IMPORTER : PartType.EXPORTER;
    }

    public boolean isImporter() {
        return importer;
    }

    public SimpleContainer getFilter() {
        return filter;
    }

    public SimpleContainer getUpgrades() {
        return upgrades;
    }

    public void setFilter(int slot, ItemStack stack) {
        filter.setItem(slot, stack.copyWithCount(1));
    }

    /** 2 FE/t, plus 1 FE/t per installed upgrade. */
    @Override
    public int energyUpkeep() {
        return 2 + UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED) + UpgradeItem.count(upgrades, UpgradeItem.Type.STACK);
    }

    public int interval() {
        return INTERVALS[Math.min(4, UpgradeItem.count(upgrades, UpgradeItem.Type.SPEED))];
    }

    public int itemsPerTransfer() {
        return BASE_ITEMS_PER_TRANSFER << Math.min(4, UpgradeItem.count(upgrades, UpgradeItem.Type.STACK));
    }

    public int status() {
        if (level() == null || level().isClientSide()) return STATUS_OK;
        if (target() == null && fluidTarget() == null) return STATUS_NO_INVENTORY;
        StorageNetwork network = network();
        if (network == null) return STATUS_NO_NETWORK;
        return network.isPowered() ? STATUS_OK : STATUS_NO_POWER;
    }

    private boolean matchesFilter(ItemResource resource) {
        if (!importer) return true;
        boolean listed = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack f = filter.getItem(i);
            if (!f.isEmpty() && resource.is(f.getItem())) {
                listed = true;
                break;
            }
        }
        return whitelist == listed;
    }

    /** Whether a fluid passes the filter: the Importer's white/blacklist, or one the Exporter lists. */
    private boolean matchesFluidFilter(FluidResource fluid) {
        boolean listed = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            if (Fluids.filterMatches(filter.getItem(i), fluid)) {
                listed = true;
                break;
            }
        }
        return importer ? whitelist == listed : listed;
    }

    @Override
    public void serverTick() {
        if (--cooldown > 0) return;
        cooldown = interval();
        StorageNetwork network = network();
        if (network == null || !network.isPowered()) return;
        ResourceHandler<ItemResource> target = target();
        if (target != null) {
            if (importer) importFrom(network, target);
            else exportTo(network, target);
        }
        ResourceHandler<FluidResource> tank = fluidTarget();
        if (tank != null) {
            if (importer) importFluids(network, tank);
            else exportFluids(network, tank);
        }
    }

    private void importFluids(StorageNetwork network, ResourceHandler<FluidResource> tank) {
        int budget = itemsPerTransfer() * MB_PER_ITEM;
        for (int slot = 0; slot < tank.size() && budget > 0; slot++) {
            FluidResource res = tank.getResource(slot);
            if (res.isEmpty() || tank.getAmountAsLong(slot) <= 0 || !matchesFluidFilter(res)) continue;
            int want = (int) Math.min(budget, network.insertFluid(res, budget, true));
            if (want <= 0) continue;
            int got;
            try (Transaction tx = Transaction.openRoot()) {
                got = tank.extract(slot, res, want, tx);
                tx.commit();
            }
            if (got <= 0) continue;
            long stored = network.insertFluid(res, got, false);
            if (stored < got) {
                try (Transaction tx = Transaction.openRoot()) {
                    tank.insert(res, (int) (got - stored), tx);
                    tx.commit();
                }
            }
            budget -= (int) stored;
        }
    }

    private void exportFluids(StorageNetwork network, ResourceHandler<FluidResource> tank) {
        int budget = itemsPerTransfer() * MB_PER_ITEM;
        for (FluidResource res : network.fluidSnapshot().keySet()) {
            if (budget <= 0) break;
            if (!matchesFluidFilter(res)) continue;
            int accepted;
            try (Transaction sim = Transaction.openRoot()) {
                accepted = tank.insert(res, budget, sim);
            }
            if (accepted <= 0) continue;
            int taken = (int) network.extractFluid(res, accepted, false);
            if (taken <= 0) continue;
            int inserted;
            try (Transaction tx = Transaction.openRoot()) {
                inserted = tank.insert(res, taken, tx);
                tx.commit();
            }
            if (inserted < taken) network.insertFluid(res, taken - inserted, false);
            budget -= inserted;
        }
    }

    private void importFrom(StorageNetwork network, ResourceHandler<ItemResource> target) {
        int budget = itemsPerTransfer();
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
                try (Transaction tx = Transaction.openRoot()) {
                    target.insert(res, (int) (got - stored), tx);
                    tx.commit();
                }
            }
            budget -= (int) stored;
        }
    }

    private void exportTo(StorageNetwork network, ResourceHandler<ItemResource> target) {
        if (filter.isEmpty()) return;
        int budget = itemsPerTransfer();
        Map<ItemResource, Long> stock = network.snapshot();
        for (int i = 0; i < FILTER_SLOTS && budget > 0; i++) {
            ItemStack f = filter.getItem(i);
            if (f.isEmpty()) continue;
            for (ItemResource res : stock.keySet()) {
                if (budget <= 0) break;
                if (!res.is(f.getItem())) continue;
                int accepted;
                try (Transaction sim = Transaction.openRoot()) {
                    accepted = target.insert(res, budget, sim);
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
            }
        }
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) player.openMenu(this, buf -> buf.writeBoolean(importer));
        return true;
    }

    @Override
    public List<ItemStack> drops() {
        List<ItemStack> list = super.drops();
        for (int i = 0; i < upgrades.getContainerSize(); i++) {
            if (!upgrades.getItem(i).isEmpty()) list.add(upgrades.getItem(i).copy());
        }
        return list;
    }

    @Override
    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("filter"), filter.getItems());
        ContainerHelper.saveAllItems(output.child("upgrades"), upgrades.getItems());
        output.putBoolean("whitelist", whitelist);
    }

    @Override
    public void load(ValueInput input) {
        filter.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), filter.getItems());
        upgrades.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("upgrades"), upgrades.getItems());
        whitelist = input.getBooleanOr("whitelist", whitelist);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(importer ? "item.ironvault.importer" : "item.ironvault.exporter");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TransferMenu(id, inventory, filter, upgrades, data, importer, this);
    }
    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        return QuickInsertTarget.insertOne(upgrades, stack);
    }

    @Override
    public Component quickInsertName() {
        return new ItemStack(PartItem.itemFor(type())).getHoverName();
    }

}
