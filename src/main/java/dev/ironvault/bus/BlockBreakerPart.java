package dev.ironvault.bus;

import dev.ironvault.crafting.CardCrafting;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.JobRequesterBlockEntity;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternItem;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.menu.WorldPartMenu;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.StorageNetwork;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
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
 * Breaks the block in front of it with the tool in its tool slot and stores what drops. It only breaks blocks the
 * tool is made for (a shovel breaks dirt but not stone, a pickaxe stone but not dirt), the tool's enchantments apply
 * and it wears out as in a player's hand. Containers (their contents would spill), unbreakable blocks and network
 * devices are left alone. It waits while the network has no room for the drops.
 * <p>
 * With an Autocrafting Card it takes a pattern for its tool: when the tool breaks it takes a new one from storage
 * (an unused one, exactly as the pattern makes it) or has the network's Autocrafters craft one.
 */
public class BlockBreakerPart extends WorldPart {
    public static final int TOOL_SLOT = 0;
    public static final int PATTERN_SLOT = 1;
    /** Ticks between attempts to craft a new tool. */
    private static final int CRAFT_CHECK = 40;

    private long craftCheckAt;
    private final SimpleContainer tool = new SimpleContainer(2) {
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
    public int menuKind() {
        return WorldPartMenu.KIND_BREAKER;
    }

    @Override
    public PartType type() {
        return PartType.BLOCK_BREAKER;
    }

    public SimpleContainer getTool() {
        return tool;
    }

    @Override
    public boolean acceptsUpgrade(UpgradeItem.Type type) {
        return type.forBreaker();
    }

    public boolean hasAutocraftingCard() {
        return UpgradeItem.count(getUpgrades(), UpgradeItem.Type.AUTOCRAFTING) > 0;
    }

    /** Whether a stack is a tool the breaker can use: anything with mining rules. */
    public static boolean isTool(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.TOOL);
    }

    /** Whether a stack is a pattern that makes a tool, so the breaker can craft its own tools from it. */
    public static boolean isToolPattern(ItemStack stack) {
        PatternData data = PatternItem.data(stack);
        return data != null && !data.output().isEmpty() && isTool(data.output());
    }

    /**
     * Whether {@code tool} is made for breaking {@code state}: it is the right tool to get its drops, or (for blocks
     * any tool drops) it mines it faster than a bare hand.
     */
    public static boolean canMine(ItemStack tool, BlockState state) {
        if (!isTool(tool)) return false;
        if (tool.isCorrectToolForDrops(state)) return true;
        return !state.requiresCorrectToolForDrops() && tool.getDestroySpeed(state) > 1.0f;
    }

    @Override
    public int work(StorageNetwork network, ServerLevel level) {
        BlockPos pos = targetPos();
        BlockState state = level.getBlockState(pos);
        if (tool.getItem(TOOL_SLOT).isEmpty()) {
            int restock = restock(network, level);
            if (restock != STATUS_OK) return restock;
        }
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return STATUS_IDLE;
        if (state.getBlock() instanceof NetworkBlock || state.getDestroySpeed(level, pos) < 0) return STATUS_REFUSED;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null && level.getCapability(Capabilities.Item.BLOCK, pos, state, blockEntity, null) != null) return STATUS_REFUSED;
        ItemStack held = tool.getItem(TOOL_SLOT).copy();
        if (!canMine(held, state)) return STATUS_NEEDS_TOOL;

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
            // Wear the tool as a player's would (Unbreaking applies); a broken tool leaves the slot empty
            held.mineBlock(level, state, pos, player);
            tool.setItem(TOOL_SLOT, held.isEmpty() ? ItemStack.EMPTY : held);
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

    /**
     * Out of tools: with an Autocrafting Card and a tool pattern, takes an unused tool from storage, or asks the
     * Autocrafters for one. Returns {@link #STATUS_OK} once a tool is in the slot, or what it is waiting for.
     */
    private int restock(StorageNetwork network, ServerLevel level) {
        ItemStack patternStack = tool.getItem(PATTERN_SLOT);
        PatternData pattern = PatternItem.data(patternStack);
        if (!hasAutocraftingCard() || pattern == null || !isToolPattern(patternStack)) return STATUS_NO_TOOL;
        ItemResource made = pattern.outputResource();
        if (network.extract(made, 1, false) > 0) {
            tool.setItem(TOOL_SLOT, made.toStack(1));
            return STATUS_OK;
        }
        CraftingJob.Source source = new CraftingJob.Source(GlobalPos.of(level.dimension(), host.getBlockPos()),
                CardCrafting.BREAKER_ROW + side.ordinal());
        if (CardCrafting.running(network, source)) return STATUS_CRAFTING_TOOL;
        long now = level.getGameTime();
        if (now < craftCheckAt) return STATUS_CANT_CRAFT;
        craftCheckAt = now + CRAFT_CHECK;
        int result = CardCrafting.request(network, source, made, 1, pattern);
        return result == JobRequesterBlockEntity.STATUS_CRAFTING ? STATUS_CRAFTING_TOOL : STATUS_CANT_CRAFT;
    }

    @Override
    public List<ItemStack> drops() {
        List<ItemStack> list = super.drops();
        for (int i = 0; i < tool.getContainerSize(); i++) {
            if (!tool.getItem(i).isEmpty()) list.add(tool.getItem(i).copy());
        }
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
        return new WorldPartMenu(id, inventory, this, tool, getUpgrades(), data(), WorldPartMenu.KIND_BREAKER);
    }
}
