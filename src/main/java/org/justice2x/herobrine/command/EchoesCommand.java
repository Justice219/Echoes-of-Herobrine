package org.justice2x.herobrine.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.suspicion.PlayerSuspicionDetail;
import org.justice2x.herobrine.suspicion.SuspicionEvent;
import org.justice2x.herobrine.suspicion.SuspicionSnapshot;

import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Hosts the `/echoes` command hierarchy used by QA, admins, and automated tests.
 */
public final class EchoesCommand {

    private EchoesCommand() {
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                literal("echoes")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(literal("status")
                                .executes(context -> {
                                    sendSnapshot(context.getSource());
                                    return 1;
                                })
                                .then(argument("player", EntityArgumentType.player())
                                        .executes(context -> {
                                            var player = EntityArgumentType.getPlayer(context, "player");
                                            sendPlayerStatus(context.getSource(), player.getUuid());
                                            return 1;
                                        })))
                        .then(literal("suspicion")
                                .then(literal("add")
                                        .then(argument("player", EntityArgumentType.player())
                                                .then(argument("amount", DoubleArgumentType.doubleArg(-50, 50))
                                                        .executes(context -> {
                                                            var player = EntityArgumentType.getPlayer(context, "player");
                                                            double amount = DoubleArgumentType.getDouble(context, "amount");
                                                            adjustPlayer(context.getSource(), player.getUuid(), amount, "command:add");
                                                            return 1;
                                                        }))))
                                .then(literal("set")
                                        .then(argument("player", EntityArgumentType.player())
                                                .then(argument("value", DoubleArgumentType.doubleArg(0, 100))
                                                        .executes(context -> {
                                                            var player = EntityArgumentType.getPlayer(context, "player");
                                                            double value = DoubleArgumentType.getDouble(context, "value");
                                                            setPlayer(context.getSource(), player.getUuid(), value, "command:set");
                                                            return 1;
                                                        }))))
                        )
                        .then(literal("trigger")
                                .then(argument("module", StringArgumentType.word())
                                        .executes(context -> {
                                            String module = StringArgumentType.getString(context, "module");
                                            context.getSource().sendFeedback(() ->
                                                            Text.literal("[Echoes] Trigger hooks are not implemented yet for module '" + module + "'.")
                                                                    .formatted(Formatting.YELLOW),
                                                    false);
                                            return 1;
                                        })))
        );
    }

    private static void sendSnapshot(ServerCommandSource source) {
        SuspicionSnapshot snapshot = Herobrine.suspicionTracker().snapshot();
        if (snapshot.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] No suspicion data recorded yet.").formatted(Formatting.GRAY), false);
            return;
        }

        StringBuilder builder = new StringBuilder("[Echoes] Players=")
                .append(snapshot.trackedPlayers())
                .append(" avg=")
                .append(format(snapshot.averagePlayerSuspicion()))
                .append(" max=")
                .append(format(snapshot.maxPlayerSuspicion()))
                .append(" | Chunks=")
                .append(snapshot.trackedChunks())
                .append(" avg=")
                .append(format(snapshot.averageChunkSuspicion()))
                .append(" max=")
                .append(format(snapshot.maxChunkSuspicion()));

        if (!snapshot.hottestPlayers().isEmpty()) {
            String hotList = snapshot.hottestPlayers().stream()
                    .map(entry -> entry.playerId().toString().substring(0, 8) + ":" + format(entry.suspicion()))
                    .collect(Collectors.joining(", "));
            builder.append(" | Hot=").append(hotList);
        }

        source.sendFeedback(() -> Text.literal(builder.toString()).formatted(Formatting.AQUA), false);
    }

    private static void sendPlayerStatus(ServerCommandSource source, java.util.UUID playerId) {
        Optional<PlayerSuspicionDetail> detail = Herobrine.suspicionTracker().playerDetails(playerId);
        if (detail.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] Player not tracked yet.").formatted(Formatting.GRAY), false);
            return;
        }

        PlayerSuspicionDetail record = detail.get();
        source.sendFeedback(() -> Text.literal("[Echoes] Player " + playerId + " suspicion=" + format(record.suspicion())), false);

        if (!record.recentEvents().isEmpty()) {
            String events = record.recentEvents().stream()
                    .limit(5)
                    .map(EchoesCommand::formatEvent)
                    .collect(Collectors.joining(" | "));
            source.sendFeedback(() -> Text.literal("  recent: " + events).formatted(Formatting.DARK_GRAY), false);
        }
    }

    private static void adjustPlayer(ServerCommandSource source, java.util.UUID playerId, double delta, String reason) {
        long time = source.getWorld().getTime();
        double value = Herobrine.suspicionTracker().adjustPlayer(playerId, delta, time, reason);
        source.sendFeedback(() -> Text.literal("[Echoes] Player " + playerId + " suspicion adjusted to " + format(value)), false);
    }

    private static void setPlayer(ServerCommandSource source, java.util.UUID playerId, double value, String reason) {
        long time = source.getWorld().getTime();
        double result = Herobrine.suspicionTracker().setPlayer(playerId, value, time, reason);
        source.sendFeedback(() -> Text.literal("[Echoes] Player " + playerId + " suspicion set to " + format(result)), false);
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private static String formatEvent(SuspicionEvent event) {
        return "t=" + event.gameTime() + " Δ" + format(event.delta()) + " → " + format(event.resultingValue()) + " (" + event.reason() + ")";
    }

    public static void bootstrap() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }
}
