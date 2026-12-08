package dev.ironvault.security;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /ironvault trust <players>}, {@code /ironvault untrust <players>} and {@code /ironvault trusted}: the
 * same list a Network Lock's window edits. Any player can run them for themselves.
 */
public final class TrustCommands {
    private TrustCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("ironvault")
                .then(Commands.literal("trust")
                        .then(Commands.argument("players", GameProfileArgument.gameProfile()).executes(c -> change(c, true))))
                .then(Commands.literal("untrust")
                        .then(Commands.argument("players", GameProfileArgument.gameProfile()).executes(c -> change(c, false))))
                .then(Commands.literal("trusted").executes(TrustCommands::list)));
    }

    private static int change(CommandContext<CommandSourceStack> context, boolean add) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        MinecraftServer server = context.getSource().getServer();
        TrustData trust = TrustData.get(server);
        Collection<NameAndId> players = GameProfileArgument.getGameProfiles(context, "players");
        int changed = 0;
        for (NameAndId target : players) {
            trust.rememberName(target.id(), target.name());
            if (target.id().equals(player.getUUID())) continue;
            boolean done = add ? trust.trust(player.getUUID(), target.id()) : trust.untrust(player.getUUID(), target.id());
            if (!done) continue;
            changed++;
            String key = add ? "commands.ironvault.trust.added" : "commands.ironvault.trust.removed";
            context.getSource().sendSuccess(() -> Component.translatable(key, target.name()), false);
        }
        if (changed == 0) {
            context.getSource().sendFailure(Component.translatable(add ? "commands.ironvault.trust.nothing_added" : "commands.ironvault.trust.nothing_removed"));
        }
        return changed;
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        MinecraftServer server = context.getSource().getServer();
        TrustData trust = TrustData.get(server);
        List<UUID> trusted = trust.trusted(player.getUUID());
        if (trusted.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.translatable("commands.ironvault.trust.none"), false);
        } else {
            String names = String.join(", ", trust.names(server, trusted));
            context.getSource().sendSuccess(() -> Component.translatable("commands.ironvault.trust.list", trusted.size(), names), false);
        }
        return trusted.size();
    }
}
