package dev.ironvault.crafting;

import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class AutocrafterBlockEntity extends BlockEntity implements MenuProvider, PowerConsumer {
    public static final int PATTERN_SLOTS = 9;
    public static final int MAX_QUEUE = 8;
    private static final int INTERVAL = 4;
    private static final int CRAFTS_PER_OPERATION = 2;

    private final SimpleContainer patterns = new SimpleContainer(PATTERN_SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return accepts(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            AutocrafterBlockEntity.this.setChanged();
        }
    };
    /** Shows the current job's result in the screen (read-only). */
    private final SimpleContainer display = new SimpleContainer(1);
    private final Deque<CraftingJob> jobs = new ArrayDeque<>();

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int id) {
            CraftingJob job = jobs.peek();
            if (job == null) return id == 5 ? 0 : -1;
            CraftingJob.StepState step = job.currentStep();
            return switch (id) {
                case 0 -> job.amount;
                case 1 -> job.stepIndex();
                case 2 -> job.stepCount();
                case 3 -> step == null ? 0 : step.done();
                case 4 -> step == null ? 0 : step.crafts();
                case 5 -> jobs.size();
                default -> job.status();
            };
        }

        @Override
        public void set(int id, int value) {
        }

        @Override
        public int getCount() {
            return 7;
        }
    };

    public AutocrafterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUTOCRAFTER.get(), pos, state);
    }

    /** Only crafting patterns: processing patterns belong in a Pattern Provider. */
    public static boolean accepts(ItemStack stack) {
        PatternData data = PatternItem.data(stack);
        return data != null && !data.processing();
    }

    public SimpleContainer getPatterns() {
        return patterns;
    }

    public List<PatternData> patternList() {
        List<PatternData> list = new ArrayList<>();
        for (int i = 0; i < PATTERN_SLOTS; i++) {
            PatternData data = PatternItem.data(patterns.getItem(i));
            if (data != null && !data.processing()) list.add(data);
        }
        return list;
    }

    /** Jobs in this Autocrafter, current first. */
    public java.util.Collection<CraftingJob> jobs() {
        return jobs;
    }

    /** Offers an item entering the network to the jobs here that are waiting for it; returns how many they took. */
    public long credit(net.neoforged.neoforge.transfer.item.ItemResource resource, long amount, boolean simulate) {
        long taken = 0;
        for (CraftingJob job : jobs) {
            if (taken >= amount) break;
            taken += job.credit(resource, amount - taken, simulate);
        }
        if (taken > 0 && !simulate) setChanged();
        return taken;
    }

    public int queueSize() {
        return jobs.size();
    }

    public boolean canAcceptJob() {
        return jobs.size() < MAX_QUEUE;
    }

    public void addJob(CraftingJob job) {
        jobs.add(job);
        setChanged();
    }

    /** 2 FE/t idle, 4 FE/t while crafting. */
    @Override
    public int energyUpkeep() {
        return jobs.isEmpty() ? 2 : 4;
    }

    public void serverTick() {
        CraftingJob job = jobs.peek();
        display.setItem(0, job == null ? ItemStack.EMPTY : job.target.toStack(Math.max(1, Math.min(64, job.amount))));
        if (job == null || !(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % INTERVAL != 0) return;
        StorageNetwork network = NetworkManager.get(serverLevel, worldPosition);
        if (network == null || !network.isPowered()) return;
        if (!job.stepsDone()) {
            job.tick(serverLevel, network, CRAFTS_PER_OPERATION);
        } else if (job.isAwaiting()) {
            job.setWaitingForResults();
        } else if (job.flush(network)) {
            jobs.poll();
            notifyRequester(serverLevel, job, Component.translatable("message.ironvault.craft.done", job.amount, job.target.getHoverName()));
        }
        setChanged();
    }

    private static void notifyRequester(ServerLevel level, CraftingJob job, Component message) {
        if (job.requester() == null) return;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(job.requester());
        if (player != null) player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.GREEN));
    }

    /** Cancels the current job and returns its items to storage (or drops what doesn't fit). */
    public void cancelCurrent() {
        CraftingJob job = jobs.peek();
        if (job != null) cancel(job);
    }

    /** Cancels a job here, running or queued, and returns its items to storage (or drops what doesn't fit). */
    public boolean cancel(CraftingJob job) {
        if (level == null || !jobs.remove(job)) return false;
        StorageNetwork network = NetworkManager.get(level, worldPosition);
        if (network == null || !job.flush(network)) {
            for (ItemStack s : job.bufferStacks()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, s);
        }
        setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("patterns"), patterns.getItems());
        output.store("jobs", CraftingJob.CODEC.listOf(), List.copyOf(jobs));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        patterns.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("patterns"), patterns.getItems());
        jobs.clear();
        input.read("jobs", CraftingJob.CODEC.listOf()).ifPresent(jobs::addAll);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) return;
        Containers.dropContents(level, pos, patterns);
        for (CraftingJob job : jobs) {
            for (ItemStack s : job.bufferStacks()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
        }
        jobs.clear();
    }

    public boolean stillValid(Player player) {
        return !isRemoved() && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new AutocrafterMenu(id, inventory, patterns, display, data, this);
    }
}
