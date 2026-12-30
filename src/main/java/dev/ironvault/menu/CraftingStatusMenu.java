package dev.ironvault.menu;

import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.crafting.Resources;
import dev.ironvault.packet.ResourceEntry;
import net.neoforged.neoforge.transfer.resource.Resource;
import dev.ironvault.packet.JobListPayload;
import dev.ironvault.setup.ModMenus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import dev.ironvault.crafting.MachineStatus;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * The Crafting Status Terminal: every crafting job on the network (each Autocrafter's queue, running job
 * first) with its progress, what it is waiting for, and a button to cancel it. The server sends the list
 * when it changes; a cancel click names a row of the last list sent.
 */
public class CraftingStatusMenu extends AbstractContainerMenu implements TerminalMenu {
    private static final int SYNC_INTERVAL = 10;
    /** At most this many awaited items per job are listed. */
    private static final int MAX_AWAITED = 4;
    /** At most this many machines per job are sent (problems first). */
    private static final int MAX_MACHINES = 8;

    /**
     * One job, as the screen shows it. {@code queue} is 0 for the job an Autocrafter is running, else its place
     * in line. {@code progress} is in thousandths; {@code machines} are the machines still working on it, the
     * one most in need of attention first.
     */
    public record JobView(Resource target, int amount, int step, int steps, int done, int crafts, int status, int queue,
                          List<ResourceEntry> awaiting, int progressPermille, List<MachineStatus> machines, int helpers) {
        public static final StreamCodec<RegistryFriendlyByteBuf, JobView> STREAM_CODEC = StreamCodec.of((buf, v) -> {
            Resources.STREAM_CODEC.encode(buf, v.target);
            buf.writeVarInt(v.amount);
            buf.writeVarInt(v.step);
            buf.writeVarInt(v.steps);
            buf.writeVarInt(v.done);
            buf.writeVarInt(v.crafts);
            buf.writeVarInt(v.status);
            buf.writeVarInt(v.queue);
            ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_AWAITED)).encode(buf, v.awaiting);
            buf.writeVarInt(v.progressPermille);
            MachineStatus.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_MACHINES)).encode(buf, v.machines);
            buf.writeVarInt(v.helpers);
        }, buf -> new JobView(Resources.STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_AWAITED)).decode(buf), buf.readVarInt(),
                MachineStatus.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_MACHINES)).decode(buf), buf.readVarInt()));

        /** Progress through the job, 0..1 (processing counts as its results come back). */
        public double progress() {
            return Math.min(1, progressPermille / 1000.0);
        }

        public ItemStack icon() {
            return Resources.icon(target);
        }
    }

    /** The jobs a list was made from, row by row, and the Autocrafters holding them. */
    private record Row(AutocrafterBlockEntity crafter, CraftingJob job) {
    }

    private final @Nullable GridHost host;
    private final @Nullable ServerPlayer player;
    private @Nullable TerminalKind universalTab;

    // Server side
    private List<Row> rows = List.of();
    private @Nullable List<JobView> sent;
    private int syncTimer;

    // Client side
    private List<JobView> clientJobs = List.of();
    private int clientVersion;

    public CraftingStatusMenu(int id, Inventory inventory, @Nullable GridHost host) {
        super(ModMenus.CRAFTING_STATUS.get(), id);
        this.host = host;
        this.player = inventory.player instanceof ServerPlayer sp ? sp : null;
    }

    /** Client-side constructor: the opener writes the wireless flag and the Universal Terminal tab. */
    public static CraftingStatusMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        boolean wireless = buf.readBoolean();
        TerminalKind tab = TerminalKind.readTab(buf);
        CraftingStatusMenu menu = new CraftingStatusMenu(id, inventory, null);
        menu.setUniversalTab(tab);
        menu.setWireless(wireless);
        return menu;
    }

    /** Every job on a network, Autocrafter by Autocrafter (in position order), running job first. */
    public static List<JobView> views(@Nullable StorageNetwork network) {
        List<JobView> views = new ArrayList<>();
        for (Row row : rows(network)) views.add(view(row));
        return views;
    }

    private static List<Row> rows(@Nullable StorageNetwork network) {
        if (network == null) return List.of();
        List<AutocrafterBlockEntity> crafters = new ArrayList<>(network.autocrafters());
        crafters.sort(Comparator.comparing(AutocrafterBlockEntity::getBlockPos));
        List<Row> rows = new ArrayList<>();
        for (AutocrafterBlockEntity crafter : crafters) {
            for (CraftingJob job : crafter.jobs()) rows.add(new Row(crafter, job));
        }
        return rows;
    }

    private static JobView view(Row row) {
        CraftingJob job = row.job();
        int queue = 0;
        for (CraftingJob j : row.crafter().jobs()) {
            if (j == job) break;
            queue++;
        }
        CraftingJob.StepState step = job.currentStep();
        List<ResourceEntry> awaiting = new ArrayList<>();
        for (Map.Entry<Resource, Long> e : job.awaitingView().entrySet()) {
            if (awaiting.size() == MAX_AWAITED) break;
            awaiting.add(new ResourceEntry(e.getKey(), e.getValue()));
        }
        // Look at the machines still working on it: how far along they are counts towards the job's progress
        Map<Integer, Double> underWay = new HashMap<>();
        Map<GlobalPos, MachineStatus> machines = new LinkedHashMap<>();
        MinecraftServer server = row.crafter().getLevel() == null ? null : row.crafter().getLevel().getServer();
        if (server != null) {
            for (CraftingJob.Machine m : job.machines()) {
                if (m.step() < 0 || m.step() >= job.stepCount()) continue;
                MachineStatus.Inspection look = MachineStatus.inspect(server, m.pos(), job.step(m.step()).pattern());
                underWay.merge(m.step(), look.underWay(), Double::sum);
                machines.putIfAbsent(m.pos(), look.status());
            }
        }
        List<MachineStatus> sorted = new ArrayList<>(machines.values());
        sorted.sort(Comparator.comparingInt(MachineStatus::severity).reversed());
        if (sorted.size() > MAX_MACHINES) sorted = new ArrayList<>(sorted.subList(0, MAX_MACHINES));
        int progress = (int) Math.round(job.progress(i -> underWay.getOrDefault(i, 0.0)) * 1000);
        return new JobView(job.target, job.amount, job.stepIndex(), job.stepCount(), step == null ? 0 : step.done(),
                step == null ? 0 : step.crafts(), job.displayStatus(), queue, awaiting, progress, List.copyOf(sorted),
                queue > 0 ? 0 : job.helpers());
    }

    @Override
    public void broadcastChanges() {
        long profile = dev.ironvault.TickProfiler.begin();
        super.broadcastChanges();
        if (player != null && host != null && --syncTimer <= 0) {
            syncTimer = SYNC_INTERVAL;
            refresh();
        }
        dev.ironvault.TickProfiler.end("terminal window open: CraftingStatusMenu", profile);
    }

    /** Rebuilds the list (server) and sends it if it changed. */
    public void refresh() {
        if (host == null) return;
        rows = rows(host.getNetwork());
        List<JobView> views = new ArrayList<>();
        for (Row row : rows) views.add(view(row));
        if (views.equals(sent)) return;
        sent = views;
        if (player != null) PacketDistributor.sendToPlayer(player, new JobListPayload(containerId, views));
    }

    /** Row {@code id} of the last list sent: cancels that job (its items go back into storage). */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= rows.size()) return false;
        Row row = rows.get(id);
        boolean cancelled = row.crafter().cancel(row.job());
        // A queued job may have moved to a spare Autocrafter since the list was sent
        if (!cancelled && host != null && host.getNetwork() != null) {
            for (AutocrafterBlockEntity crafter : host.getNetwork().autocrafters()) {
                if (crafter.cancel(row.job())) {
                    cancelled = true;
                    break;
                }
            }
        }
        syncTimer = 0;
        return cancelled;
    }

    // ------------------------------------------------------------------ client

    public void setClientJobs(List<JobView> jobs) {
        clientJobs = List.copyOf(jobs);
        clientVersion++;
    }

    public List<JobView> clientJobs() {
        return clientJobs;
    }

    public int clientVersion() {
        return clientVersion;
    }

    @Override
    public @Nullable GridHost host() {
        return host;
    }

    @Override
    public @Nullable TerminalKind universalTab() {
        return universalTab;
    }

    @Override
    public void setUniversalTab(@Nullable TerminalKind tab) {
        this.universalTab = tab;
    }

    private boolean wireless;

    @Override
    public boolean wireless() {
        return wireless;
    }

    @Override
    public void setWireless(boolean wireless) {
        this.wireless = wireless;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return host == null || host.isStillValid(player);
    }
}
