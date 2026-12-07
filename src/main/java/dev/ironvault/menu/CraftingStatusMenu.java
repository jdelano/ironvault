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
import java.util.List;
import java.util.Map;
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

    /** One job, as the screen shows it. {@code queue} is 0 for the job an Autocrafter is running, else its place in line. */
    public record JobView(Resource target, int amount, int step, int steps, int done, int crafts, int status, int queue,
                          List<ResourceEntry> awaiting) {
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
        }, buf -> new JobView(Resources.STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_AWAITED)).decode(buf)));

        /** Progress through the job, 0..1. */
        public double progress() {
            if (steps <= 0) return 0;
            return Math.min(1, (step + (crafts == 0 ? 0 : (double) done / crafts)) / steps);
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
        buf.readBoolean();
        TerminalKind tab = TerminalKind.readTab(buf);
        CraftingStatusMenu menu = new CraftingStatusMenu(id, inventory, null);
        menu.setUniversalTab(tab);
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
        List<AutocrafterBlockEntity> crafters = network.autocrafters();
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
        // Every step done and results still out: that's waiting, whatever the Autocrafter last noted
        int status = step == null && job.isAwaiting() ? CraftingJob.STATUS_WAITING_RESULTS : job.status();
        return new JobView(job.target, job.amount, job.stepIndex(), job.stepCount(), step == null ? 0 : step.done(),
                step == null ? 0 : step.crafts(), status, queue, awaiting);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (player == null || host == null || --syncTimer > 0) return;
        syncTimer = SYNC_INTERVAL;
        refresh();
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

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return host == null || host.isStillValid(player);
    }
}
