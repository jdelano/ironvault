package dev.ironvault.crafting;

import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * A pattern encoded in a Pattern Encoding Terminal. Crafting patterns go in an Autocrafter, processing
 * patterns in a Pattern Provider next to the machine; either way their result becomes craftable.
 */
public class PatternItem extends Item {
    public PatternItem(Properties properties) {
        super(properties);
    }

    public static @Nullable PatternData data(ItemStack stack) {
        return stack.get(ModComponents.PATTERN.get());
    }

    /** Sneak-using a pattern on a block does nothing, so it is only wiped when sneak-used in the air. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        return player != null && player.isSecondaryUseActive() ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    /** Sneak-use in the air (pointing at no block) to wipe the pattern back to a Blank Pattern. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        player.setItemInHand(hand, new ItemStack(ModItems.BLANK_PATTERN.get(), stack.getCount()));
        player.sendOverlayMessage(Component.translatable("message.ironvault.pattern.cleared"));
        level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 0.8f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        PatternData data = data(stack);
        return data == null ? super.getName(stack)
                : Component.translatable("item.ironvault.encoded_pattern.of", Resources.name(data.mainOutput()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        PatternData data = data(stack);
        if (data == null) return;
        builder.accept(Component.translatable(data.processing() ? "tooltip.ironvault.pattern.processing" : switch (data.kind()) {
            case STONECUTTING -> "tooltip.ironvault.pattern.stonecutting";
            case SMITHING -> "tooltip.ironvault.pattern.smithing";
            default -> "tooltip.ironvault.pattern.crafting";
        }).withStyle(ChatFormatting.AQUA));
        if (data.hasFaces()) builder.accept(Component.translatable("tooltip.ironvault.pattern.faces").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (data.substitutes()) builder.accept(Component.translatable("tooltip.ironvault.pattern.substitutes").withStyle(ChatFormatting.DARK_AQUA));
        boolean first = true;
        for (Map.Entry<Resource, Long> e : data.results().entrySet()) {
            boolean fluid = Resources.bucketed(e.getKey());
            String key = first ? fluid ? "tooltip.ironvault.pattern.output_fluid" : "tooltip.ironvault.pattern.output"
                    : fluid ? "tooltip.ironvault.pattern.byproduct_fluid" : "tooltip.ironvault.pattern.byproduct";
            Object amount = fluid ? Resources.fluidAmount(e.getValue()) : e.getValue();
            builder.accept(Component.translatable(key, amount, Resources.name(e.getKey()))
                    .withStyle(first ? ChatFormatting.GREEN : ChatFormatting.DARK_GREEN));
            first = false;
        }
        builder.accept(Component.translatable("tooltip.ironvault.pattern.inputs").withStyle(ChatFormatting.GRAY));
        for (Map.Entry<Resource, Long> e : data.ingredients().entrySet()) {
            net.minecraft.network.chat.MutableComponent line = Resources.bucketed(e.getKey())
                    ? Component.literal("  " + Resources.fluidAmount(e.getValue()) + " ").append(Resources.name(e.getKey()))
                    : Component.literal("  " + e.getValue() + "x ").append(Resources.name(e.getKey()));
            builder.accept(line.withStyle(ChatFormatting.DARK_GRAY));
        }
        builder.accept(Component.translatable("tooltip.ironvault.pattern.wipe_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
