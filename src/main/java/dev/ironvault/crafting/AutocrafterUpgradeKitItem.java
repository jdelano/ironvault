package dev.ironvault.crafting;

import dev.ironvault.setup.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sneak-used on an Autocrafter, turns it into an Advanced Autocrafter where it stands. The block entity is
 * kept (see {@link AutocrafterBlock#shouldChangedStateKeepBlockEntity}), so its patterns, memory disks,
 * the contents of its memory and its jobs all carry over.
 */
public class AutocrafterUpgradeKitItem extends Item {
    public AutocrafterUpgradeKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(ModBlocks.ADVANCED_AUTOCRAFTER.get())) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.ironvault.upgrade_kit.already").withStyle(ChatFormatting.YELLOW));
            }
            return InteractionResult.FAIL;
        }
        if (!state.is(ModBlocks.AUTOCRAFTER.get())) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;
        if (!upgrade(serverLevel, pos)) return InteractionResult.FAIL;
        if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
        player.sendOverlayMessage(Component.translatable("message.ironvault.upgrade_kit.done").withStyle(ChatFormatting.GREEN));
        return InteractionResult.SUCCESS;
    }

    /** Swaps an Autocrafter for an Advanced Autocrafter, keeping its block entity; false if there was none to keep. */
    public static boolean upgrade(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof AutocrafterBlockEntity crafter) || crafter.isAdvanced()) return false;
        // Anyone with the old window open gets it closed: the advanced one has a different layout
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p.containerMenu instanceof AutocrafterMenu menu && menu.blockEntity() == crafter) p.closeContainer();
        }
        level.setBlock(pos, ModBlocks.ADVANCED_AUTOCRAFTER.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) != crafter) return false;
        crafter.setChanged();
        return true;
    }
}
