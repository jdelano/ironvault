package dev.ironvault.bus;

import dev.ironvault.menu.StorageBusMenu;
import dev.ironvault.network.FluidHandlerStorage;
import dev.ironvault.network.FluidStorage;
import dev.ironvault.network.HandlerStorage;
import dev.ironvault.network.ItemStorage;
import dev.ironvault.storage.Fluids;
import dev.ironvault.storage.TagFilter;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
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
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Like a Chest Link, with settings: a filter for what may be stored, a priority (higher is filled
 * first), an access mode (insert and extract, insert only, or extract only), and a limit: at most that many of each
 * kind are put in the target (buckets of each fluid or chemical), the rest going to other storage.
 */
public class StorageBusPart extends Part implements MenuProvider {
    public static final int FILTER_SLOTS = 9;
    public static final int MAX_PRIORITY = 999;
    public static final int MAX_LIMIT = 999_999;

    public enum Access {
        BOTH, INSERT_ONLY, EXTRACT_ONLY;

        public Access next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private final SimpleContainer filter = new SimpleContainer(FILTER_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            StorageBusPart.this.setChanged();
        }
    };
    private boolean whitelist = true;
    private TagFilter tags = TagFilter.EMPTY;
    private int priority;
    private Access access = Access.BOTH;
    /** At most this many of each item (buckets of each fluid or chemical) go into the target; 0 for no limit. */
    private int limit;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case 0 -> whitelist ? 1 : 0;
                case 1 -> priority + MAX_PRIORITY; // kept non-negative for syncing
                default -> access.ordinal();
            };
        }

        @Override
        public void set(int id, int value) {
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public StorageBusPart(CableBusBlockEntity host, Direction side) {
        super(host, side);
    }

    @Override
    public PartType type() {
        return PartType.STORAGE_BUS;
    }

    @Override
    public int energyUpkeep() {
        return 2;
    }

    public SimpleContainer getFilter() {
        return filter;
    }

    public void setFilter(int slot, ItemStack stack) {
        filter.setItem(slot, stack.copyWithCount(1));
    }

    public TagFilter tags() {
        return tags;
    }

    public void setTags(String text) {
        tags = TagFilter.parse(text);
        setChanged();
    }

    public void toggleWhitelist() {
        whitelist = !whitelist;
        setChanged();
    }

    public void cycleAccess() {
        access = access.next();
        setChanged();
    }

    public void addPriority(int delta) {
        priority = Mth.clamp(priority + delta, -MAX_PRIORITY, MAX_PRIORITY);
        setChanged();
    }

    public void setAccess(Access access) {
        this.access = access;
        setChanged();
    }

    public int limit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = Math.clamp(limit, 0, MAX_LIMIT);
        setChanged();
    }

    /** How much of an insert fits under the limit, given how much the target holds (in the limit's units times {@code unit}). */
    private long underLimit(long amount, long held, long unit) {
        return limit <= 0 ? amount : Math.max(0, Math.min(amount, limit * unit - held));
    }

    public void setPriority(int priority) {
        this.priority = Mth.clamp(priority, -MAX_PRIORITY, MAX_PRIORITY);
        setChanged();
    }

    /** Its settings decide what the network puts in and the order it fills its storages: the network gathers them again. */
    @Override
    protected void setChanged() {
        super.setChanged();
        storagesChanged();
    }

    /** A block placed in front, broken or changed: the network gathers its storages again. */
    @Override
    protected void targetChanged() {
        storagesChanged();
    }

    /** An empty filter (no slots, no tags or mods) accepts everything. */
    private boolean accepts(ItemResource resource) {
        if (filter.isEmpty() && tags.isEmpty()) return true;
        boolean listed = tags.matches(resource);
        for (int i = 0; i < FILTER_SLOTS && !listed; i++) {
            ItemStack f = filter.getItem(i);
            if (!f.isEmpty() && resource.is(f.getItem())) listed = true;
        }
        return whitelist == listed;
    }

    @Override
    public void provideStorages(Consumer<ItemStorage> consumer) {
        if (target() == null) return;
        HandlerStorage inner = new HandlerStorage(this::target, priority);
        consumer.accept(new ItemStorage() {
            @Override
            public void collect(Map<ItemResource, Long> out) {
                if (access != Access.INSERT_ONLY) inner.collect(out);
            }

            @Override
            public long insert(ItemResource resource, long amount, boolean simulate) {
                if (access == Access.EXTRACT_ONLY || !accepts(resource)) return 0;
                long room = underLimit(amount, limit > 0 ? inner.amount(resource) : 0, 1);
                return room <= 0 ? 0 : inner.insert(resource, room, simulate);
            }

            @Override
            public long extract(ItemResource resource, long amount, boolean simulate) {
                return access == Access.INSERT_ONLY ? 0 : inner.extract(resource, amount, simulate);
            }

            @Override
            public boolean contains(ItemResource resource) {
                return access != Access.INSERT_ONLY && inner.contains(resource);
            }

            @Override
            public long amount(ItemResource resource) {
                return access == Access.INSERT_ONLY ? 0 : inner.amount(resource);
            }

            @Override
            public int priority() {
                return priority;
            }
        });
    }

    /** Fluids go by the fluid inside each filter item (a lava bucket lists lava). An empty filter accepts every fluid. */
    private boolean accepts(FluidResource resource) {
        if (filter.isEmpty() && tags.isEmpty()) return true;
        boolean listed = tags.matches(resource);
        for (int i = 0; i < FILTER_SLOTS && !listed; i++) {
            if (Fluids.filterMatches(filter.getItem(i), resource)) listed = true;
        }
        return whitelist == listed;
    }

    /** A tank (or any block with a fluid handler) behind the bus is network fluid storage too. */
    @Override
    public void provideFluidStorages(Consumer<FluidStorage> consumer) {
        if (fluidTarget() == null) return;
        FluidHandlerStorage inner = new FluidHandlerStorage(this::fluidTarget, priority);
        consumer.accept(new FluidStorage() {
            @Override
            public void collect(Map<FluidResource, Long> out) {
                if (access != Access.INSERT_ONLY) inner.collect(out);
            }

            @Override
            public long insert(FluidResource resource, long amount, boolean simulate) {
                if (access == Access.EXTRACT_ONLY || !accepts(resource)) return 0;
                long room = underLimit(amount, limit > 0 ? inner.amount(resource) : 0, 1000);
                return room <= 0 ? 0 : inner.insert(resource, room, simulate);
            }

            @Override
            public long extract(FluidResource resource, long amount, boolean simulate) {
                return access == Access.INSERT_ONLY ? 0 : inner.extract(resource, amount, simulate);
            }

            @Override
            public boolean contains(FluidResource resource) {
                return access != Access.INSERT_ONLY && inner.contains(resource);
            }

            @Override
            public long amount(FluidResource resource) {
                return access == Access.INSERT_ONLY ? 0 : inner.amount(resource);
            }

            @Override
            public int priority() {
                return priority;
            }
        });
    }

    /** Chemicals go by a chemical marker or the chemical in a Mekanism tank in the filter, or a tag or mod. */
    private boolean accepts(dev.ironvault.storage.ChemicalResource resource) {
        if (filter.isEmpty() && tags.isEmpty()) return true;
        return whitelist == dev.ironvault.storage.StorageFilter.listed(filter.getItems(), false, tags, resource);
    }

    /** A Mekanism chemical tank (or any block with chemical tanks) behind the bus is network chemical storage too. */
    @Override
    public void provideChemicalStorages(Consumer<dev.ironvault.network.ChemicalStorage> consumer) {
        if (chemicalTarget() == null) return;
        consumer.accept(new dev.ironvault.network.ChemicalStorage() {
            @Override
            public void collect(Map<dev.ironvault.storage.ChemicalResource, Long> out) {
                if (access == Access.INSERT_ONLY) return;
                dev.ironvault.storage.ChemicalHandler tanks = chemicalTarget();
                if (tanks == null) return;
                for (int i = 0; i < tanks.tanks(); i++) {
                    dev.ironvault.storage.ChemicalResource c = tanks.resource(i);
                    long amount = tanks.amount(i);
                    if (!c.isEmpty() && amount > 0) out.merge(c, amount, Long::sum);
                }
            }

            @Override
            public long insert(dev.ironvault.storage.ChemicalResource resource, long amount, boolean simulate) {
                if (access == Access.EXTRACT_ONLY || !accepts(resource)) return 0;
                dev.ironvault.storage.ChemicalHandler tanks = chemicalTarget();
                if (tanks == null) return 0;
                long held = 0;
                if (limit > 0) for (int i = 0; i < tanks.tanks(); i++) if (resource.equals(tanks.resource(i))) held += tanks.amount(i);
                long room = underLimit(amount, held, 1000);
                return room <= 0 ? 0 : tanks.insert(resource, room, simulate);
            }

            @Override
            public long extract(dev.ironvault.storage.ChemicalResource resource, long amount, boolean simulate) {
                if (access == Access.INSERT_ONLY) return 0;
                dev.ironvault.storage.ChemicalHandler tanks = chemicalTarget();
                return tanks == null ? 0 : tanks.extract(resource, amount, simulate);
            }

            @Override
            public boolean contains(dev.ironvault.storage.ChemicalResource resource) {
                if (access == Access.INSERT_ONLY) return false;
                dev.ironvault.storage.ChemicalHandler tanks = chemicalTarget();
                if (tanks == null) return false;
                for (int i = 0; i < tanks.tanks(); i++) if (resource.equals(tanks.resource(i)) && tanks.amount(i) > 0) return true;
                return false;
            }

            @Override
            public int priority() {
                return priority;
            }
        });
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) player.openMenu(this, buf -> {
            buf.writeUtf(tags.text(), TagFilter.MAX_LENGTH);
            buf.writeVarInt(limit);
        });
        return true;
    }

    @Override
    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("filter"), filter.getItems());
        output.putBoolean("whitelist", whitelist);
        if (!tags.text().isEmpty()) output.putString("tags", tags.text());
        output.putInt("priority", priority);
        output.putString("access", access.name());
        if (limit > 0) output.putInt("limit", limit);
    }

    @Override
    public void load(ValueInput input) {
        filter.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), filter.getItems());
        whitelist = input.getBooleanOr("whitelist", true);
        tags = TagFilter.parse(input.getStringOr("tags", ""));
        priority = input.getIntOr("priority", 0);
        limit = Math.clamp(input.getIntOr("limit", 0), 0, MAX_LIMIT);
        try {
            access = Access.valueOf(input.getStringOr("access", "BOTH"));
        } catch (IllegalArgumentException e) {
            access = Access.BOTH;
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("item.ironvault.storage_bus");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new StorageBusMenu(id, inventory, filter, data, this, tags.text(), limit);
    }
}
