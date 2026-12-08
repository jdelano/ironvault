package dev.ironvault.bus;

import dev.ironvault.menu.WorldPartMenu;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.StorageNetwork;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Breaks the block in front of it and stores what drops. A tool in its tool slot is used for the drops, so Fortune
 * and Silk Touch apply, and it never wears out. Blocks that need a tool it doesn't have are left alone, as are
 * containers (their contents would spill), unbreakable blocks and network devices. It waits while the network
 * has no room for the drops.
 */
public class BlockBreakerPart extends WorldPart {
    private final SimpleContainer tool = new SimpleContainer(1) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            BlockBreakerPart.this.setChanged();
        }
    };

    public BlockBreakerPart(CableBusBlockEntity host, Direction side) {
        super(host, side);
    }

    @Override
    public PartType type() {
        return PartType.BLOCK_BREAKER;
    }

    public SimpleContainer getTool() {
        return tool;
    }

    @Override
    public int work(StorageNetwork network, ServerLevel level) {
        BlockPos pos = targetPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return STATUS_IDLE;
        if (state.getBlock() instanceof NetworkBlock || state.getDestroySpeed(level, pos) < 0) return STATUS_REFUSED;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null && level.getCapability(Capabilities.Item.BLOCK, pos, state, blockEntity, null) != null) return STATUS_REFUSED;
        ItemStack held = tool.getItem(0).copy();
        if (state.requiresCorrectToolForDrops() && !held.isCorrectToolForDrops(state)) return STATUS_NEEDS_TOOL;

        FakePlayer player = standIn(level, held);
        try {
            if (NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, player)).isCanceled()) return STATUS_REFUSED;
            Map<ItemResource, Long> drops = new LinkedHashMap<>();
            for (ItemStack drop : Block.getDrops(state, level, pos, blockEntity, player, held)) {
                if (!drop.isEmpty()) drops.merge(ItemResource.of(drop), (long) drop.getCount(), Long::sum);
            }
            for (Map.Entry<ItemResource, Long> e : drops.entrySet()) {
                if (network.insert(e.getKey(), e.getValue(), true) < e.getValue()) return STATUS_FULL;
            }
            if (!level.destroyBlock(pos, false, player)) return STATUS_REFUSED;
            for (Map.Entry<ItemResource, Long> e : drops.entrySet()) {
                long left = e.getValue() - network.insert(e.getKey(), e.getValue(), false);
                // Room is checked first; anything that still doesn't fit drops where the block was
                while (left > 0) {
                    int n = (int) Math.min(left, e.getKey().getMaxStackSize());
                    Block.popResource(level, pos, e.getKey().toStack(n));
                    left -= n;
                }
            }
            return STATUS_OK;
        } finally {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    @Override
    public List<ItemStack> drops() {
        List<ItemStack> list = super.drops();
        if (!tool.getItem(0).isEmpty()) list.add(tool.getItem(0).copy());
        return list;
    }

    @Override
    public void save(ValueOutput output) {
        super.save(output);
        ContainerHelper.saveAllItems(output.child("tool"), tool.getItems());
    }

    @Override
    public void load(ValueInput input) {
        super.load(input);
        tool.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("tool"), tool.getItems());
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new WorldPartMenu(id, inventory, this, tool, getUpgrades(), data(), true);
    }
}
