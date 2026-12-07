package dev.ironvault.item;

import dev.ironvault.menu.GridHost;
import dev.ironvault.menu.GridMenu;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A pocket Terminal. Sneak-use it on any network block to bind it, then use it anywhere in range. */
public class WirelessTerminalItem extends Item {
    public static final double RANGE = 128.0;

    public WirelessTerminalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(level.getBlockState(context.getClickedPos()).getBlock() instanceof NetworkBlock)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            context.getItemInHand().set(ModComponents.WIRELESS_LINK.get(), GlobalPos.of(level.dimension(), context.getClickedPos().immutable()));
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.linked").withStyle(ChatFormatting.GREEN));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        if (link == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.unlinked").withStyle(ChatFormatting.YELLOW));
            return InteractionResult.FAIL;
        }
        Host host = new Host(serverPlayer, link, hand);
        if (!host.inRange()) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.out_of_range").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        if (host.getNetwork() == null) {
            player.sendOverlayMessage(Component.translatable("message.ironvault.wireless.no_network").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new GridMenu(id, inv, host), stack.getHoverName()), buf -> {});
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        GlobalPos link = stack.get(ModComponents.WIRELESS_LINK.get());
        if (link == null) {
            builder.accept(Component.translatable("tooltip.ironvault.wireless.unlinked").withStyle(ChatFormatting.YELLOW));
        } else {
            builder.accept(Component.translatable("tooltip.ironvault.wireless.linked",
                    link.pos().getX(), link.pos().getY(), link.pos().getZ()).withStyle(ChatFormatting.GRAY));
        }
    }

    /** Keeps the wireless menu open only while the item is held and the player is in range. */
    private record Host(ServerPlayer player, GlobalPos link, InteractionHand hand) implements GridHost {
        boolean inRange() {
            return player.level().dimension() == link.dimension()
                    && player.distanceToSqr(link.pos().getCenter()) <= RANGE * RANGE;
        }

        @Override
        public @Nullable StorageNetwork getNetwork() {
            ServerLevel level = player.level().getServer().getLevel(link.dimension());
            return level == null ? null : NetworkManager.get(level, link.pos());
        }

        @Override
        public boolean isStillValid(Player p) {
            return p.getItemInHand(hand).getItem() instanceof WirelessTerminalItem && inRange();
        }
    }
}
