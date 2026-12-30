package dev.ironvault.item;

import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.NetworkView;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.packet.NetworkViewPayload;
import dev.ironvault.security.NetworkAccess;
import dev.ironvault.setup.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Shows a network while held: right-click a cable or device to pick its network, and its cables, devices, cable parts,
 * Ferrite Beads, Wireless Hubs' reach and wireless links are drawn over the world, through walls. Sneak-use in the air
 * to stop. The server maps the network twice a second for whoever holds one.
 */
public class NetworkVisualizerItem extends Item {
    private static final int INTERVAL = 10;

    public NetworkVisualizerItem(Properties properties) {
        super(properties);
    }

    /** Before the block's own use, so clicking a terminal or a drive picks its network instead of opening it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return pick(context);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return pick(context);
    }

    private static InteractionResult pick(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player == null || !(level.getBlockState(pos).getBlock() instanceof NetworkBlock)) return InteractionResult.PASS;
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            StorageNetwork network = NetworkManager.get(serverLevel, pos);
            if (network != null && !NetworkAccess.canUse(player, network)) {
                player.sendOverlayMessage(Component.translatable("message.ironvault.visualizer.locked").withStyle(ChatFormatting.RED));
                return InteractionResult.FAIL;
            }
            context.getItemInHand().set(ModComponents.VISUALIZED_NETWORK.get(), GlobalPos.of(level.dimension(), pos.immutable()));
            player.sendOverlayMessage(Component.translatable("message.ironvault.visualizer.picked", pos.getX(), pos.getY(), pos.getZ())
                    .withStyle(ChatFormatting.GREEN));
            send(serverPlayer, context.getItemInHand(), serverLevel);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            if (player.isSecondaryUseActive() && stack.has(ModComponents.VISUALIZED_NETWORK.get())) {
                stack.remove(ModComponents.VISUALIZED_NETWORK.get());
                if (player instanceof ServerPlayer serverPlayer) PacketDistributor.sendToPlayer(serverPlayer, new NetworkViewPayload(NetworkView.EMPTY));
                player.sendOverlayMessage(Component.translatable("message.ironvault.visualizer.cleared"));
            } else if (!stack.has(ModComponents.VISUALIZED_NETWORK.get())) {
                player.sendOverlayMessage(Component.translatable("message.ironvault.visualizer.hint"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        long profile = dev.ironvault.TickProfiler.begin();
        tickHeld(stack, level, owner, slot);
        dev.ironvault.TickProfiler.end("Network Visualizer held (per player)", profile);
    }

    private void tickHeld(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof ServerPlayer player)) return;
        if (player.getMainHandItem() != stack && player.getOffhandItem() != stack) return;
        if ((level.getGameTime() + player.getId()) % INTERVAL != 0) return;
        send(player, stack, level);
    }

    /** Maps the picked network around the player and sends it to them, with a summary over the hotbar. */
    private static void send(ServerPlayer player, ItemStack stack, ServerLevel level) {
        GlobalPos target = stack.get(ModComponents.VISUALIZED_NETWORK.get());
        if (target == null) return;
        ServerLevel at = level.getServer().getLevel(target.dimension());
        StorageNetwork network = at != null && at.isLoaded(target.pos()) ? NetworkManager.get(at, target.pos()) : null;
        if (network == null || !NetworkAccess.canUse(player, network)) {
            PacketDistributor.sendToPlayer(player, new NetworkViewPayload(NetworkView.EMPTY));
            player.sendOverlayMessage(Component.translatable(network == null ? "message.ironvault.visualizer.gone" : "message.ironvault.visualizer.locked")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        NetworkView view = NetworkView.build(network, at == level ? target.pos() : BlockPos.ZERO, level, player.position());
        PacketDistributor.sendToPlayer(player, new NetworkViewPayload(view));
        player.sendOverlayMessage(Component.translatable("message.ironvault.visualizer.summary", view.deviceCount(), view.cableCount(),
                view.partCount(), view.links().size()));
    }
}
