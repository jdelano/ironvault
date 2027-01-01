package dev.ironvault.bus;

import dev.ironvault.menu.WorldPartMenu;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.StorageNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Places blocks from the network in the space in front of it, the way a player would (logs line up with the part,
 * stairs and furnaces turn to face it). Up to nine blocks are listed; it places the first one the network holds.
 * It waits while the space is taken, and never places network devices.
 */
public class BlockPlacerPart extends WorldPart {
    public static final int FILTER_SLOTS = 9;

    private final SimpleContainer filter = new SimpleContainer(FILTER_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            BlockPlacerPart.this.setChanged();
        }
    };

    public BlockPlacerPart(CableBusBlockEntity host, Direction side) {
        super(host, side);
    }

    @Override
    public int menuKind() {
        return WorldPartMenu.KIND_PLACER;
    }

    @Override
    public PartType type() {
        return PartType.BLOCK_PLACER;
    }

    public SimpleContainer getFilter() {
        return filter;
    }

    public void setFilter(int slot, ItemStack stack) {
        if (slot < 0 || slot >= FILTER_SLOTS) return;
        filter.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    /** Whether the placer can place this item at all: a block that isn't a network device. */
    public static boolean placeable(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && !(item.getBlock() instanceof NetworkBlock);
    }

    @Override
    public int work(StorageNetwork network, ServerLevel level) {
        BlockPos pos = targetPos();
        BlockState there = level.getBlockState(pos);
        if (!there.canBeReplaced()) return STATUS_IDLE;
        boolean listed = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack f = filter.getItem(i);
            if (!placeable(f)) continue;
            listed = true;
            ItemResource resource = ItemResource.of(f);
            if (network.extract(resource, 1, true) < 1) continue;
            return place(network, level, resource, pos);
        }
        return listed ? STATUS_NONE_STORED : STATUS_NOTHING_LISTED;
    }

    private int place(StorageNetwork network, ServerLevel level, ItemResource resource, BlockPos pos) {
        if (network.extract(resource, 1, false) < 1) return STATUS_NONE_STORED;
        ItemStack stack = resource.toStack(1);
        FakePlayer player = standIn(level, stack);
        try {
            // As if the player clicked the face of the cable this part sits on
            Vec3 hit = Vec3.atCenterOf(host.getBlockPos()).relative(side, 0.5);
            UseOnContext context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack,
                    new BlockHitResult(hit, side, host.getBlockPos(), false));
            boolean placed = stack.useOn(context).consumesAction() && !level.getBlockState(pos).canBeReplaced();
            ItemStack left = player.getMainHandItem();
            if (!left.isEmpty()) network.insert(ItemResource.of(left), left.getCount(), false);
            return placed ? STATUS_OK : STATUS_REFUSED;
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    @Override
    public void save(ValueOutput output) {
        super.save(output);
        ContainerHelper.saveAllItems(output.child("filter"), filter.getItems());
    }

    @Override
    public void load(ValueInput input) {
        super.load(input);
        filter.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("filter"), filter.getItems());
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new WorldPartMenu(id, inventory, this, filter, getUpgrades(), data(), WorldPartMenu.KIND_PLACER);
    }
}
