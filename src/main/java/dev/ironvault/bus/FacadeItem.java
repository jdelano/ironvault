package dev.ironvault.bus;

import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A thin cover for one side of a cable bus that looks like any full block. Parts behind it keep working. */
public class FacadeItem extends Item {
    public FacadeItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(BlockState state) {
        ItemStack stack = new ItemStack(ModItems.FACADE.get());
        stack.set(ModComponents.FACADE_STATE.get(), state);
        return stack;
    }

    public static @Nullable BlockState stateOf(ItemStack stack) {
        return stack.get(ModComponents.FACADE_STATE.get());
    }

    /** Full, solid, plain blocks (no block entities) can become facades. */
    public static boolean canBeFacade(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) return false;
        BlockState state = blockItem.getBlock().defaultBlockState();
        return !state.hasBlockEntity()
                && state.getRenderShape() == RenderShape.MODEL
                && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    @Override
    public Component getName(ItemStack stack) {
        BlockState state = stateOf(stack);
        return state == null ? super.getName(stack) : Component.translatable("item.ironvault.facade.of", state.getBlock().getName());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockState state = stateOf(context.getItemInHand());
        if (state == null) return InteractionResult.FAIL;
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        // Facades only go on cables: on the clicked (free) side of a bus that has a cable in it. They never
        // start a bus of their own, so one can't be stuck onto another facade or a bare wall.
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CableBusBlockEntity bus)
                || !bus.hasCore() || !bus.canAddFacade(context.getClickedFace())) {
            return InteractionResult.FAIL;
        }
        bus.setFacade(context.getClickedFace(), state);
        context.getLevel().playSound(null, bus.getBlockPos(), state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1f, 1f);
        if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }
}
