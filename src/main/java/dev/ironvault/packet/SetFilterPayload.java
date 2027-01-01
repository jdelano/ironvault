package dev.ironvault.packet;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.TransferMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: set a filter slot of an Importer/Exporter/Storage Bus, or a Job Requester's job (dragged in from JEI). */
public record SetFilterPayload(int containerId, int slot, ItemStack stack) implements CustomPacketPayload {
    public static final Type<SetFilterPayload> TYPE = new Type<>(Ironvault.id("set_filter"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetFilterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetFilterPayload::containerId,
            ByteBufCodecs.VAR_INT, SetFilterPayload::slot,
            ItemStack.OPTIONAL_STREAM_CODEC, SetFilterPayload::stack,
            SetFilterPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetFilterPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != payload.containerId()) return;
        if (player.containerMenu instanceof TransferMenu menu && menu.stillValid(player)) menu.setFilter(payload.slot(), payload.stack());
        if (player.containerMenu instanceof dev.ironvault.menu.StorageBusMenu menu && menu.stillValid(player)) menu.setFilter(payload.slot(), payload.stack());
        if (player.containerMenu instanceof dev.ironvault.menu.WorldPartMenu menu && menu.stillValid(player)) menu.setFilter(payload.slot(), payload.stack());
        if (player.containerMenu instanceof dev.ironvault.menu.DiskDriveMenu menu && menu.stillValid(player)) menu.setFilter(payload.slot(), payload.stack());
        if (player.containerMenu instanceof dev.ironvault.workbench.DiskWorkbenchMenu menu && menu.stillValid(player)) menu.setFilter(payload.slot(), payload.stack());
        if (player.containerMenu instanceof dev.ironvault.crafting.JobRequesterMenu menu && menu.stillValid(player)) menu.setTarget(payload.slot(), payload.stack());
        if (player.containerMenu instanceof dev.ironvault.iface.InterfaceMenu menu && menu.stillValid(player)) menu.setTarget(payload.slot(), payload.stack());
        if (player.containerMenu instanceof dev.ironvault.menu.LevelEmitterMenu menu && menu.stillValid(player) && payload.slot() == 0) menu.setWatched(payload.stack());
        if (player.containerMenu instanceof dev.ironvault.menu.AutoStockMenu menu && menu.stillValid(player)) {
            menu.setEntry(payload.slot(), payload.stack(), dev.ironvault.menu.AutoStockMenu.startingAmount(payload.stack().copyWithCount(1)));
        }
    }
}
