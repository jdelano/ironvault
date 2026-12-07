package dev.ironvault.wireless;

import dev.ironvault.setup.ModComponents;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** A Wireless Client as an item: sneak-use it on a Wireless Hub to link it, then place it on the remote network. */
public class WirelessClientItem extends BlockItem {
    public WirelessClientItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player != null && player.isSecondaryUseActive() && level.getBlockEntity(context.getClickedPos()) instanceof WirelessHubBlockEntity hub) {
            if (!level.isClientSide()) {
                GlobalPos link = hub.globalPos();
                context.getItemInHand().set(ModComponents.WIRELESS_LINK.get(), link);
                player.sendOverlayMessage(Component.translatable("message.ironvault.wireless_client.linked", where(link)).withStyle(ChatFormatting.GREEN));
            }
            return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, builder, flag);
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        builder.accept(link == null ? Component.translatable("tooltip.ironvault.wireless_client.unlinked").withStyle(ChatFormatting.YELLOW)
                : Component.translatable("tooltip.ironvault.wireless_client.linked", where(link)).withStyle(ChatFormatting.GRAY));
    }

    /** "x, y, z in Dimension". */
    public static Component where(GlobalPos pos) {
        return Component.translatable("gui.ironvault.wireless.where", pos.pos().getX(), pos.pos().getY(), pos.pos().getZ(), dimensionName(pos.dimension()));
    }

    /** A readable dimension name: "Overworld", "The Nether", or the id's path in title case for others. */
    public static Component dimensionName(ResourceKey<Level> dimension) {
        var id = dimension.identifier();
        String key = "dimension." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        StringBuilder fallback = new StringBuilder();
        for (String word : id.getPath().replace('/', ' ').split("[_ ]")) {
            if (word.isEmpty()) continue;
            if (!fallback.isEmpty()) fallback.append(' ');
            fallback.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return Component.translatableWithFallback(key, fallback.toString());
    }
}
