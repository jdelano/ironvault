package dev.ironvault.power;

import dev.ironvault.Config;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.NetworkBlock;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The Accelerator Cards in a Pattern Provider or Interface: up to three, and with them the machines it's attached to run
 * 2, 4 or 8 times as fast. Each game tick, while the network runs, it ticks each machine's block entity 1, 3 or 7 more
 * times, and the network pays for every extra tick in FE (the device's upkeep). Only machines with something to tick
 * (block entities) are sped up: not crops, not Iron Vault's own blocks, not blocks tagged
 * {@code ironvault:not_accelerated}. A machine is sped up by one device at a time, however many touch it.
 */
public final class Accelerator {
    public static final int SLOTS = 3;
    /** Blocks pack makers keep from being sped up (spawners by default). */
    public static final TagKey<Block> NOT_ACCELERATED = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("ironvault", "not_accelerated"));

    /** Per level, the machines already sped up this tick, so two devices on one machine don't add up. */
    private static final Map<Level, Claims> CLAIMS = new WeakHashMap<>();

    private static final class Claims {
        long tick = Long.MIN_VALUE;
        final LongOpenHashSet positions = new LongOpenHashSet();
    }

    private final Supplier<@Nullable Level> level;
    private final Supplier<BlockPos> pos;
    private final Supplier<Direction[]> sides;
    private final Runnable changed;
    private final SimpleContainer cards = new SimpleContainer(SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return UpgradeItem.is(stack, UpgradeItem.Type.ACCELERATOR);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            changed.run();
        }
    };
    /** Machines it sped up last tick, for its upkeep. */
    private int accelerated;

    public Accelerator(Supplier<@Nullable Level> level, Supplier<BlockPos> pos, Supplier<Direction[]> sides, Runnable changed) {
        this.level = level;
        this.pos = pos;
        this.sides = sides;
        this.changed = changed;
    }

    public SimpleContainer cards() {
        return cards;
    }

    /** Cards in use: those in, up to the server's limit. */
    public int cardsInUse() {
        if (!Config.acceleratorEnabled()) return 0;
        return Math.min(UpgradeItem.count(cards, UpgradeItem.Type.ACCELERATOR), Config.acceleratorMaxCards());
    }

    /** How many times as fast its machines run: 1, 2, 4 or 8. */
    public int speed() {
        return 1 << cardsInUse();
    }

    /** FE per tick it costs the network: each extra tick of each machine it sped up last tick. */
    public int upkeep() {
        return accelerated * (speed() - 1) * Config.acceleratorFePerTick();
    }

    public int accelerated() {
        return accelerated;
    }

    /** Speeds up the machines on its sides for this tick. Call once a tick, only while the network runs. */
    public void tick() {
        accelerated = 0;
        int extra = speed() - 1;
        if (extra <= 0 || !(level.get() instanceof ServerLevel serverLevel)) return;
        Claims claims = CLAIMS.computeIfAbsent(serverLevel, l -> new Claims());
        long now = serverLevel.getGameTime();
        if (claims.tick != now) {
            claims.tick = now;
            claims.positions.clear();
        }
        BlockPos here = pos.get();
        for (Direction dir : sides.get()) {
            BlockPos at = here.relative(dir);
            if (!serverLevel.isLoaded(at)) continue;
            BlockState state = serverLevel.getBlockState(at);
            if (state.getBlock() instanceof NetworkBlock || state.is(NOT_ACCELERATED)) continue;
            BlockEntity be = serverLevel.getBlockEntity(at);
            if (be == null || be.isRemoved()) continue;
            BlockEntityTicker<BlockEntity> ticker = ticker(serverLevel, state, be);
            if (ticker == null || !claims.positions.add(at.asLong())) continue;
            for (int i = 0; i < extra && !be.isRemoved() && serverLevel.getBlockEntity(at) == be; i++) {
                ticker.tick(serverLevel, at, serverLevel.getBlockState(at), be);
            }
            accelerated++;
        }
    }

    @SuppressWarnings("unchecked")
    private static @Nullable BlockEntityTicker<BlockEntity> ticker(Level level, BlockState state, BlockEntity be) {
        return state.getTicker(level, (BlockEntityType<BlockEntity>) be.getType());
    }

    public void save(ValueOutput output) {
        if (!cards.isEmpty()) ContainerHelper.saveAllItems(output.child("accelerator_cards"), cards.getItems());
    }

    public void load(ValueInput input) {
        cards.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("accelerator_cards"), cards.getItems());
    }

    /** Takes the cards out, for dropping when the device is broken. */
    public void takeDrops(List<ItemStack> out) {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = cards.removeItemNoUpdate(i);
            if (!stack.isEmpty()) out.add(stack);
        }
    }
}
