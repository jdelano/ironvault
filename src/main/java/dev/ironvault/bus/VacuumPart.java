package dev.ironvault.bus;

import dev.ironvault.menu.WorldPartMenu;
import dev.ironvault.network.StorageNetwork;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Pulls dropped items lying near the block in front of it into the network: a mob farm's drops, a Block Breaker's,
 * anything lying around. It reaches {@link #range()} blocks from that block in every direction (0: just that block).
 * Up to nine items are listed, and it takes only those, or everything but those (with an empty list, everything),
 * matched by kind whatever their damage, enchantments or name. Items wait out their pickup delay, as for a player
 * (two seconds after a player throws one), and it leaves items meant for one player and items other mods mark as not
 * to be moved. What storage can't take stays where it lies.
 */
public class VacuumPart extends WorldPart {
    public static final int FILTER_SLOTS = 9;
    public static final int MAX_RANGE = 8;
    public static final int DEFAULT_RANGE = 3;
    /** Item entities it takes in one attempt; a farm with more has the rest taken on the next. */
    static final int MAX_PER_ATTEMPT = 64;
    /** Items whose pull shows a puff of particles, per attempt. */
    private static final int PUFFS_PER_ATTEMPT = 8;

    private final SimpleContainer filter = new SimpleContainer(FILTER_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            VacuumPart.this.setChanged();
        }
    };
    /** Only listed items (true), or all but listed (false, the default: an empty list takes everything). */
    private boolean whitelist;
    private int range = DEFAULT_RANGE;

    public VacuumPart(CableBusBlockEntity host, Direction side) {
        super(host, side);
    }

    @Override
    public PartType type() {
        return PartType.VACUUM;
    }

    @Override
    public int menuKind() {
        return WorldPartMenu.KIND_VACUUM;
    }

    public SimpleContainer getFilter() {
        return filter;
    }

    public void setFilter(int slot, ItemStack stack) {
        if (slot < 0 || slot >= FILTER_SLOTS) return;
        filter.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    public boolean isWhitelist() {
        return whitelist;
    }

    public void setWhitelist(boolean whitelist) {
        this.whitelist = whitelist;
        setChanged();
    }

    public int range() {
        return range;
    }

    public void setRange(int range) {
        this.range = Math.clamp(range, 0, MAX_RANGE);
        setChanged();
    }

    /** The space it takes items from: every block within {@link #range()} of the block in front of it. */
    public AABB area() {
        return new AABB(targetPos()).inflate(range);
    }

    /** The side of the area in blocks: 2 x range + 1. */
    public static int areaSide(int range) {
        return 2 * range + 1;
    }

    /** Whether the list lets it take this item. */
    public boolean allows(ItemStack stack) {
        boolean listed = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack f = filter.getItem(i);
            if (!f.isEmpty() && ItemStack.isSameItem(f, stack)) {
                listed = true;
                break;
            }
        }
        return whitelist == listed;
    }

    /**
     * Whether an item on the ground may be taken: alive, past its pickup delay, not meant for one player, not marked
     * by another mod as not to be moved by machines, and allowed by the list.
     */
    public boolean pullable(ItemEntity item) {
        return item.isAlive() && !item.hasPickUpDelay() && item.getTarget() == null && !preventsMachines(item) && allows(item.getItem());
    }

    /**
     * The tag other mods put on an item entity so magnets and vacuums leave it (Botania, Mekanism and others): honoured
     * unless it also allows machines.
     */
    public static boolean preventsMachines(ItemEntity item) {
        var data = item.getPersistentData();
        return data.contains("PreventRemoteMovement") && !data.contains("AllowMachineRemoteMovement");
    }

    /** 2 FE/t, 1 more per Speed Upgrade, and 1 more for every 2 blocks of range. */
    @Override
    public int energyUpkeep() {
        return super.energyUpkeep() + range / 2;
    }

    @Override
    public int work(StorageNetwork network, ServerLevel level) {
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, area(), this::pullable);
        if (items.isEmpty()) return STATUS_IDLE;
        boolean took = false;
        boolean full = false;
        int puffs = 0;
        for (int i = 0; i < items.size() && i < MAX_PER_ATTEMPT; i++) {
            ItemEntity item = items.get(i);
            ItemStack stack = item.getItem();
            int count = stack.getCount();
            ItemStack rest = network.insertStack(stack);
            if (rest.getCount() < count) {
                took = true;
                if (puffs++ < PUFFS_PER_ATTEMPT) {
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, item.getX(), item.getY() + 0.2, item.getZ(), 4, 0.1, 0.1, 0.1, 0.02);
                }
                if (rest.isEmpty()) item.discard();
                else item.setItem(rest);
            }
            if (!rest.isEmpty()) full = true;
        }
        return took ? STATUS_OK : full ? STATUS_FULL : STATUS_IDLE;
    }

    @Override
    protected int extraData(int id) {
        return id == 2 ? range : id == 3 ? (whitelist ? 1 : 0) : 0;
    }

    @Override
    public void save(ValueOutput output) {
        super.save(output);
        ContainerHelper.saveAllItems(output.child("filter"), filter.getItems());
        output.putBoolean("whitelist", whitelist);
        output.putInt("range", range);
    }

    @Override
    public void load(ValueInput input) {
        super.load(input);
        filter.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), filter.getItems());
        whitelist = input.getBooleanOr("whitelist", false);
        range = Math.clamp(input.getIntOr("range", DEFAULT_RANGE), 0, MAX_RANGE);
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new WorldPartMenu(id, inventory, this, filter, getUpgrades(), data(), WorldPartMenu.KIND_VACUUM);
    }
}
