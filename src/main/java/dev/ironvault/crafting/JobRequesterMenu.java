package dev.ironvault.crafting;

import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.packet.JobRequesterStatePayload;
import dev.ironvault.setup.ModMenus;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * A Job Requester's window: rows of eight job slots (ghost items) with a tick box under each, the chosen job's
 * settings beside them, the Stack Upgrade slot and the player's inventory. Settings and what each job is doing
 * come from the server in a {@link JobRequesterStatePayload}; edits go back in a JobRequesterEditPayload.
 */
public class JobRequesterMenu extends AbstractContainerMenu {
    public static final int GRID_X = 8;
    public static final int GRID_Y = 18;
    /** A job slot, then its tick box under it. */
    public static final int ROW_H = 27;
    public static final int WIDTH = 280;
    /** The Stack Upgrades' place under the job editor, where the window says how many rows are open. */
    public static final int UPGRADE_X = 177;
    public static final int UPGRADE_Y = 176;
    public static final int INVENTORY_Y = 158;
    public static final int UPGRADE_SLOT = JobRequesterBlockEntity.MAX_JOBS;
    public static final int PLAYER_START = UPGRADE_SLOT + JobRequesterBlockEntity.MAX_UPGRADES;
    private static final int SYNC_INTERVAL = 5;

    /** One job as the screen sees it. */
    /** {@code shortOf}: what a job is short of while it waits for ingredients (status missing or keeping). */
    public record JobView(boolean enabled, int batch, int max, int keep, int status, long stock, long crafting,
                          List<dev.ironvault.packet.ResourceEntry> shortOf) {
        public static final JobView EMPTY = new JobView(false, 0, 0, 0, JobRequesterBlockEntity.STATUS_OFF, 0, 0, List.of());
        private static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, List<dev.ironvault.packet.ResourceEntry>> SHORT_CODEC =
                dev.ironvault.packet.ResourceEntry.STREAM_CODEC.apply(ByteBufCodecs.list(JobRequesterBlockEntity.MAX_SHORT));
        public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, JobView> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public JobView decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
                return new JobView(buf.readBoolean(), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf),
                        ByteBufCodecs.VAR_LONG.decode(buf), SHORT_CODEC.decode(buf));
            }

            @Override
            public void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, JobView v) {
                buf.writeBoolean(v.enabled());
                ByteBufCodecs.VAR_INT.encode(buf, v.batch());
                ByteBufCodecs.VAR_INT.encode(buf, v.max());
                ByteBufCodecs.VAR_INT.encode(buf, v.keep());
                ByteBufCodecs.VAR_INT.encode(buf, v.status());
                ByteBufCodecs.VAR_LONG.encode(buf, v.stock());
                ByteBufCodecs.VAR_LONG.encode(buf, v.crafting());
                SHORT_CODEC.encode(buf, v.shortOf());
            }
        };
    }

    private final Container targets;
    private final Container upgrades;
    private final @Nullable JobRequesterBlockEntity be;
    private @Nullable ServerPlayer player;
    private List<JobView> sent = List.of();
    private int syncTimer;
    /** Client side: the last state the server sent. */
    private List<JobView> clientJobs = List.of();

    public JobRequesterMenu(int id, Inventory inventory, Container targets, Container upgrades, @Nullable JobRequesterBlockEntity be) {
        super(ModMenus.JOB_REQUESTER.get(), id);
        this.targets = targets;
        this.upgrades = upgrades;
        this.be = be;
        if (inventory.player instanceof ServerPlayer sp) player = sp;
        for (int i = 0; i < JobRequesterBlockEntity.MAX_JOBS; i++) {
            int job = i;
            addSlot(new Slot(targets, i, GRID_X + (i % JobRequesterBlockEntity.COLUMNS) * 18,
                    GRID_Y + (i / JobRequesterBlockEntity.COLUMNS) * ROW_H) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean isActive() {
                    return job < unlockedJobs();
                }
            });
        }
        for (int i = 0; i < JobRequesterBlockEntity.MAX_UPGRADES; i++) {
            addSlot(new dev.ironvault.menu.UpgradeSlot(upgrades, i, dev.ironvault.menu.UpgradePanel.slotX(WIDTH), dev.ironvault.menu.UpgradePanel.slotY(i),
                    t -> t == UpgradeItem.Type.STACK));
        }
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
    }

    public static JobRequesterMenu client(int id, Inventory inventory) {
        return new JobRequesterMenu(id, inventory, new SimpleContainer(JobRequesterBlockEntity.MAX_JOBS),
                new SimpleContainer(JobRequesterBlockEntity.MAX_UPGRADES), null);
    }

    public int unlockedRows() {
        return JobRequesterBlockEntity.unlockedRows(upgrades);
    }

    public int unlockedJobs() {
        return JobRequesterBlockEntity.COLUMNS * unlockedRows();
    }

    public ItemStack target(int job) {
        return targets.getItem(job);
    }

    /** Client side: the job's settings and state (blank until the server has sent them). */
    public JobView job(int job) {
        return job >= 0 && job < clientJobs.size() ? clientJobs.get(job) : JobView.EMPTY;
    }

    public void setClientJobs(List<JobView> jobs) {
        clientJobs = jobs;
    }

    /** Sets a job's item (from a click with an item, or a JEI drag). Server side it also resets the job's settings. */
    public void setTarget(int job, ItemStack stack) {
        if (job < 0 || job >= unlockedJobs()) return;
        if (be != null) be.setTarget(job, stack);
        else targets.setItem(job, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    public void edit(int job, int batch, int max, int keep) {
        if (be != null && job >= 0 && job < unlockedJobs()) be.edit(job, batch, max, keep);
    }

    /**
     * Clicking a job slot picks what is held: left-click with a filled bucket (or tank) picks its fluid, right-click
     * the item itself. Right-clicking it empty-handed clears the job.
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < JobRequesterBlockEntity.MAX_JOBS) {
            if (input != ContainerInput.PICKUP && input != ContainerInput.QUICK_MOVE) return;
            ItemStack carried = getCarried();
            if (!carried.isEmpty()) setTarget(slotIndex, GhostFluid.ghostFrom(carried, button == 0));
            else if (button == 1) setTarget(slotIndex, ItemStack.EMPTY);
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    /** Button {@code n} ticks or unticks job {@code n}. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= unlockedJobs()) return false;
        if (be != null) be.toggle(id);
        return true;
    }

    /** Shift-click: a Stack Upgrade goes into its slot; any other item becomes the first free job. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < UPGRADE_SLOT) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (slotIndex < PLAYER_START) {
            ItemStack copy = stack.copy();
            if (!moveItemStackTo(stack, PLAYER_START, PLAYER_START + 36, true)) return ItemStack.EMPTY;
            slot.setChanged();
            return copy;
        }
        if (UpgradeItem.is(stack, UpgradeItem.Type.STACK)) {
            dev.ironvault.menu.UpgradeSlot.distribute(stack, slots, UPGRADE_SLOT, PLAYER_START);
            return ItemStack.EMPTY;
        }
        int free = -1;
        for (int i = 0; i < unlockedJobs(); i++) {
            ItemStack t = targets.getItem(i);
            if (ItemStack.isSameItemSameComponents(t, stack)) return ItemStack.EMPTY;
            if (t.isEmpty() && free < 0) free = i;
        }
        if (free >= 0) setTarget(free, stack);
        return ItemStack.EMPTY;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (be == null || player == null || --syncTimer > 0) return;
        syncTimer = SYNC_INTERVAL;
        sync();
    }

    /** Sends every job's settings and state if they changed. */
    public void sync() {
        if (be == null || player == null || be.getLevel() == null) return;
        List<JobView> views = be.views(NetworkManager.get(be.getLevel(), be.getBlockPos()));
        if (views.equals(sent)) return;
        sent = new ArrayList<>(views);
        PacketDistributor.sendToPlayer(player, new JobRequesterStatePayload(containerId, views));
    }

    @Override
    public boolean stillValid(Player player) {
        return be == null || be.stillValid(player);
    }
}
