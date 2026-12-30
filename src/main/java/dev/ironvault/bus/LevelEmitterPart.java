package dev.ironvault.bus;

import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.menu.LevelEmitterMenu;
import dev.ironvault.network.StorageNetwork;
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
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Gives off a redstone signal on its side when the network holds at least (or less than) a set amount of one
 * item or fluid. It powers the block it faces strongly, the way a lever powers its block.
 */
public class LevelEmitterPart extends Part implements MenuProvider {
    public static final long MAX_THRESHOLD = 999_999_999L;
    private static final int CHECK_INTERVAL = 10;

    public static final int STATUS_OK = 0;
    public static final int STATUS_OFFLINE = 1;
    public static final int STATUS_NOTHING = 2;

    private final SimpleContainer filter = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            LevelEmitterPart.this.setChanged();
            cooldown = 0;
        }
    };
    private long threshold = 1;
    /** False: on while the network holds at least the threshold. True: on while it holds less. */
    private boolean below;
    private boolean lit;
    private long stored;
    private int status = STATUS_NOTHING;
    private int cooldown;
    private boolean started;

    /** The stored amount travels in three 15-bit pieces: data slots are sent as shorts. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            return switch (id) {
                case 0 -> below ? 1 : 0;
                case 1 -> lit ? 1 : 0;
                case 2 -> status;
                case 3 -> (int) (stored & 0x7FFF);
                case 4 -> (int) (stored >> 15 & 0x7FFF);
                default -> (int) Math.min(0x7FFF, stored >> 30);
            };
        }

        @Override
        public void set(int id, int value) {
            if (id != 0) return;
            below = value != 0;
            cooldown = 0;
            LevelEmitterPart.this.setChanged();
        }

        @Override
        public int getCount() {
            return 6;
        }
    };

    public LevelEmitterPart(CableBusBlockEntity host, Direction side) {
        super(host, side);
    }

    @Override
    public PartType type() {
        return PartType.LEVEL_EMITTER;
    }

    public SimpleContainer getFilter() {
        return filter;
    }

    public long threshold() {
        return threshold;
    }

    public void setThreshold(long threshold) {
        this.threshold = Math.clamp(threshold, 0, MAX_THRESHOLD);
        cooldown = 0;
        setChanged();
    }

    public boolean below() {
        return below;
    }

    public void setBelow(boolean below) {
        this.below = below;
        cooldown = 0;
        setChanged();
    }

    @Override
    public int signal() {
        return lit ? 15 : 0;
    }

    @Override
    public boolean lit() {
        return lit;
    }

    @Override
    public void serverTick() {
        if (!started) {
            started = true;
            cooldown = firstCountdown(CHECK_INTERVAL);
        }
        if (--cooldown > 0) return;
        cooldown = CHECK_INTERVAL;
        update();
    }

    /** Counts what it watches and turns the signal on or off. */
    void update() {
        StorageNetwork network = network();
        ItemStack watched = filter.getItem(0);
        boolean on = false;
        stored = 0;
        if (watched.isEmpty()) {
            status = STATUS_NOTHING;
        } else if (network == null || !network.isPowered()) {
            status = STATUS_OFFLINE;
        } else {
            status = STATUS_OK;
            FluidResource fluid = GhostFluid.resource(watched);
            long limit = threshold;
            dev.ironvault.storage.ChemicalResource chemical = dev.ironvault.crafting.GhostChemical.resource(watched);
            if (!chemical.isEmpty()) {
                // Chemicals count in buckets, like fluids
                stored = network.countChemical(chemical);
                limit = threshold * 1000;
            } else if (fluid.isEmpty()) {
                stored = network.count(ItemResource.of(watched));
            } else {
                stored = network.countFluid(fluid);
                limit = threshold * 1000;
            }
            on = below ? stored < limit : stored >= limit;
        }
        if (on != lit) {
            lit = on;
            host.signalChanged(side);
        }
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) {
            update();
            player.openMenu(this, buf -> buf.writeVarLong(threshold));
        }
        return true;
    }

    @Override
    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("filter"), filter.getItems());
        output.putLong("threshold", threshold);
        output.putBoolean("below", below);
        output.putBoolean("lit", lit);
    }

    @Override
    public void load(ValueInput input) {
        filter.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), filter.getItems());
        threshold = Math.clamp(input.getLongOr("threshold", 1), 0, MAX_THRESHOLD);
        below = input.getBooleanOr("below", false);
        lit = input.getBooleanOr("lit", false);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("item.ironvault.level_emitter");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new LevelEmitterMenu(id, inventory, filter, data, this, threshold);
    }
}
