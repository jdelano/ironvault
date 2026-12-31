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
 * Gives off a redstone signal on its side, by one item, fluid or chemical. It powers the block it faces strongly, the way
 * a lever powers its block. Modes:
 * <ul>
 * <li>{@link #MODE_AT_LEAST} / {@link #MODE_BELOW}: while the network holds at least (or less than) an amount;</li>
 * <li>{@link #MODE_LATCHED}: on once the network holds less than the amount, and on until it holds a second amount (a
 * farm runs from low to full, not on and off around one number);</li>
 * <li>{@link #MODE_WHILE_CRAFTING}: while a running job on the network still has some to make, or waits for it;</li>
 * <li>{@link #MODE_TO_CRAFT}: the item becomes craftable through the emitter (a pattern that makes it from nothing,
 * {@link #craftPattern}); a job that needs it turns the signal on, and it stays on until what the job waits for has come
 * into the network (from a farm or machine the signal runs).</li>
 * </ul>
 */
public class LevelEmitterPart extends Part implements MenuProvider {
    public static final long MAX_THRESHOLD = 999_999_999L;
    private static final int CHECK_INTERVAL = 10;

    public static final int MODE_AT_LEAST = 0;
    public static final int MODE_BELOW = 1;
    public static final int MODE_LATCHED = 2;
    public static final int MODE_WHILE_CRAFTING = 3;
    public static final int MODE_TO_CRAFT = 4;
    public static final int MODES = 5;

    public static final int STATUS_OK = 0;
    public static final int STATUS_OFFLINE = 1;
    public static final int STATUS_NOTHING = 2;

    private final SimpleContainer filter = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            LevelEmitterPart.this.setChanged();
            cooldown = 0;
            if (mode == MODE_TO_CRAFT) patternsChanged();
        }
    };
    private long threshold = 1;
    /** Latched: the amount at which the signal goes off again (at least the threshold). */
    private long until = 1;
    private int mode = MODE_AT_LEAST;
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
                case 0 -> mode;
                case 1 -> lit ? 1 : 0;
                case 2 -> status;
                case 3 -> (int) (stored & 0x7FFF);
                case 4 -> (int) (stored >> 15 & 0x7FFF);
                default -> (int) Math.min(0x7FFF, stored >> 30);
            };
        }

        @Override
        public void set(int id, int value) {
            if (id == 0) setMode(value);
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

    /** Latched: the amount the signal goes off at. */
    public long until() {
        return until;
    }

    public void setUntil(long until) {
        this.until = Math.clamp(until, 0, MAX_THRESHOLD);
        cooldown = 0;
        setChanged();
    }

    public boolean below() {
        return mode == MODE_BELOW;
    }

    public void setBelow(boolean below) {
        setMode(below ? MODE_BELOW : MODE_AT_LEAST);
    }

    public int mode() {
        return mode;
    }

    public void setMode(int mode) {
        int next = Math.floorMod(mode, MODES);
        if (next == this.mode) return;
        boolean crafting = this.mode == MODE_TO_CRAFT || next == MODE_TO_CRAFT;
        this.mode = next;
        cooldown = 0;
        setChanged();
        if (crafting) patternsChanged();
    }

    /** Whether it watches anything in millibuckets (a fluid or a chemical), so its amounts are in buckets. */
    private boolean bucketed() {
        ItemStack watched = filter.getItem(0);
        return GhostFluid.isFluid(watched) || dev.ironvault.crafting.GhostChemical.isChemical(watched);
    }

    /** What it watches, as a resource (empty for nothing). */
    public net.neoforged.neoforge.transfer.resource.Resource watched() {
        ItemStack watched = filter.getItem(0);
        if (watched.isEmpty()) return ItemResource.EMPTY;
        dev.ironvault.storage.ChemicalResource chemical = dev.ironvault.crafting.GhostChemical.resource(watched);
        if (!chemical.isEmpty()) return chemical;
        FluidResource fluid = GhostFluid.resource(watched);
        return fluid.isEmpty() ? ItemResource.of(watched) : fluid;
    }

    /**
     * To craft: the pattern it offers the network, making one of what it watches (a bucket of a fluid or chemical) from
     * nothing. Null in the other modes, or watching nothing.
     */
    public dev.ironvault.crafting.@Nullable PatternData craftPattern() {
        if (mode != MODE_TO_CRAFT) return null;
        ItemStack watched = filter.getItem(0);
        if (watched.isEmpty()) return null;
        FluidResource fluid = GhostFluid.resource(watched);
        if (!fluid.isEmpty()) {
            return dev.ironvault.crafting.PatternData.processing(java.util.List.of(), java.util.List.of(), java.util.List.of(),
                    java.util.List.of(fluid.toStack(1000)));
        }
        dev.ironvault.storage.ChemicalResource chemical = dev.ironvault.crafting.GhostChemical.resource(watched);
        ItemStack out = chemical.isEmpty() ? watched.copyWithCount(1) : dev.ironvault.crafting.GhostChemical.stack(chemical, 1000);
        return dev.ironvault.crafting.PatternData.processing(java.util.List.of(), java.util.List.of(out));
    }

    /** To craft: a job has asked for what it makes; the signal goes on at the next look. Returns where it is. */
    public net.minecraft.core.GlobalPos requested() {
        cooldown = 0;
        return net.minecraft.core.GlobalPos.of(java.util.Objects.requireNonNull(level()).dimension(), host.getBlockPos());
    }

    private void patternsChanged() {
        StorageNetwork.patternsChanged(level(), host.getBlockPos());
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
            net.neoforged.neoforge.transfer.resource.Resource resource = watched();
            stored = network.countAny(resource);
            // Fluids and chemicals are set in buckets and counted in millibuckets
            long scale = bucketed() ? 1000 : 1;
            long limit = threshold * scale;
            on = switch (mode) {
                case MODE_BELOW -> stored < limit;
                case MODE_LATCHED -> lit ? stored < Math.max(until, threshold) * scale : stored < limit;
                case MODE_WHILE_CRAFTING -> crafting(network, resource);
                case MODE_TO_CRAFT -> asked(network);
                default -> stored >= limit;
            };
        }
        if (on != lit) {
            lit = on;
            host.signalChanged(side);
        }
    }

    /** Whether a running job on the network still has some of {@code resource} to make, or waits for it to come back. */
    private static boolean crafting(StorageNetwork network, net.neoforged.neoforge.transfer.resource.Resource resource) {
        for (dev.ironvault.crafting.AutocrafterBlockEntity crafter : network.autocrafters()) {
            var it = crafter.jobs().iterator();
            if (!it.hasNext()) continue;
            dev.ironvault.crafting.CraftingJob job = it.next();
            if (job.isFinished()) continue;
            if (job.awaited(resource) > 0) return true;
            for (int i = job.stepIndex(); i < job.stepCount(); i++) {
                dev.ironvault.crafting.CraftingJob.StepState step = job.step(i);
                if (step.done() < step.crafts() && step.pattern().mainOutput().equals(resource)) return true;
            }
        }
        return false;
    }

    /** To craft: whether a job waits on this emitter for what it makes. */
    private boolean asked(StorageNetwork network) {
        dev.ironvault.crafting.PatternData pattern = craftPattern();
        if (pattern == null || level() == null) return false;
        net.minecraft.core.GlobalPos here = net.minecraft.core.GlobalPos.of(level().dimension(), host.getBlockPos());
        for (dev.ironvault.crafting.AutocrafterBlockEntity crafter : network.autocrafters()) {
            for (dev.ironvault.crafting.CraftingJob job : crafter.jobs()) {
                for (dev.ironvault.crafting.CraftingJob.Machine m : job.machines()) {
                    if (m.pos().equals(here) && m.step() < job.stepCount() && job.step(m.step()).pattern().equals(pattern)) return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) {
            update();
            player.openMenu(this, buf -> {
                buf.writeVarLong(threshold);
                buf.writeVarLong(until);
            });
        }
        return true;
    }

    @Override
    public void save(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child("filter"), filter.getItems());
        output.putLong("threshold", threshold);
        output.putLong("until", until);
        output.putInt("mode", mode);
        output.putBoolean("below", mode == MODE_BELOW);
        output.putBoolean("lit", lit);
    }

    @Override
    public void load(ValueInput input) {
        filter.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), filter.getItems());
        threshold = Math.clamp(input.getLongOr("threshold", 1), 0, MAX_THRESHOLD);
        until = Math.clamp(input.getLongOr("until", threshold), 0, MAX_THRESHOLD);
        // Saved before 0.9.0: only "below"
        mode = Math.floorMod(input.getIntOr("mode", input.getBooleanOr("below", false) ? MODE_BELOW : MODE_AT_LEAST), MODES);
        lit = input.getBooleanOr("lit", false);
        if (mode == MODE_TO_CRAFT) patternsChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("item.ironvault.level_emitter");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new LevelEmitterMenu(id, inventory, filter, data, this, threshold, until);
    }
}
