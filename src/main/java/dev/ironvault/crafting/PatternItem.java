package dev.ironvault.crafting;

import dev.ironvault.setup.ModComponents;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.transfer.item.ItemResource;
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

    @Override
    public Component getName(ItemStack stack) {
        PatternData data = data(stack);
        return data == null ? super.getName(stack)
                : Component.translatable("item.ironvault.encoded_pattern.of", data.output().getHoverName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        PatternData data = data(stack);
        if (data == null) return;
        builder.accept(Component.translatable(data.processing() ? "tooltip.ironvault.pattern.processing" : "tooltip.ironvault.pattern.crafting")
                .withStyle(ChatFormatting.AQUA));
        builder.accept(Component.translatable("tooltip.ironvault.pattern.output", data.outputCount(), data.output().getHoverName())
                .withStyle(ChatFormatting.GREEN));
        for (ItemStack extra : data.byproducts()) {
            builder.accept(Component.translatable("tooltip.ironvault.pattern.byproduct", extra.getCount(), extra.getHoverName())
                    .withStyle(ChatFormatting.DARK_GREEN));
        }
        builder.accept(Component.translatable("tooltip.ironvault.pattern.inputs").withStyle(ChatFormatting.GRAY));
        for (Map.Entry<ItemResource, Integer> e : data.inputCounts().entrySet()) {
            builder.accept(Component.literal("  " + e.getValue() + "x ").append(e.getKey().getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
