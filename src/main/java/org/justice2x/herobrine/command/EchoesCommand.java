package org.justice2x.herobrine.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.config.ConfigService;
import org.justice2x.herobrine.encounter.EncounterContext;
import org.justice2x.herobrine.encounter.EncounterDirector;
import org.justice2x.herobrine.encounter.EncounterPersona;
import org.justice2x.herobrine.migration.FogMigrationService;
import org.justice2x.herobrine.migration.MigrationResult;
import org.justice2x.herobrine.suspicion.PlayerSuspicionDetail;
import org.justice2x.herobrine.suspicion.SuspicionEvent;
import org.justice2x.herobrine.suspicion.SuspicionSnapshot;
import org.justice2x.herobrine.testing.TestScenarioRegistry;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Hosts the `/echoes` command hierarchy used by QA, admins, and automated tests.
 */
public final class EchoesCommand {

    private static final DateTimeFormatter AUDIT_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());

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
                                .then(argument("module", IdentifierArgumentType.identifier())
                                        .executes(context -> {
                                            Identifier module = IdentifierArgumentType.getIdentifier(context, "module");
                                            return triggerModule(context.getSource(), module, null);
                                        })
                                        .then(argument("player", EntityArgumentType.player())
                                                .executes(context -> {
                                                    Identifier module = IdentifierArgumentType.getIdentifier(context, "module");
                                                    ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
                                                    return triggerModule(context.getSource(), module, player);
                                                }))))
                        .then(literal("persona")
                                .then(literal("get")
                                        .then(argument("player", EntityArgumentType.player())
                                                .executes(context -> {
                                                    ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
                                                    EncounterPersona persona = director().resolvePersona(player.getUuid());
                                                    context.getSource().sendFeedback(() ->
                                                                    Text.literal("[Echoes] Persona override for " + player.getName().getString() + ": " + persona)
                                                                            .formatted(Formatting.AQUA),
                                                            false);
                                                    return 1;
                                                })))
                                .then(literal("set")
                                        .then(argument("player", EntityArgumentType.player())
                                                .then(argument("persona", StringArgumentType.word())
                                                        .executes(context -> {
                                                            ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
                                                            EncounterPersona persona = parsePersona(StringArgumentType.getString(context, "persona"));
                                                            director().setPersona(player.getUuid(), persona);
                                                            context.getSource().sendFeedback(() ->
                                                                            Text.literal("[Echoes] Persona for " + player.getName().getString() + " set to " + persona)
                                                                                    .formatted(Formatting.GREEN),
                                                                    true);
                                                            return 1;
                                                        }))))
                                .then(literal("clear")
                                        .then(argument("player", EntityArgumentType.player())
                                                .executes(context -> {
                                                    ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
                                                    boolean removed = director().clearPersona(player.getUuid());
                                                    Formatting color = removed ? Formatting.GREEN : Formatting.YELLOW;
                                                    String message = removed ? "cleared" : "no override to clear";
                                                    context.getSource().sendFeedback(() ->
                                                                    Text.literal("[Echoes] Persona override for " + player.getName().getString() + " " + message)
                                                                            .formatted(color),
                                                            true);
                                                    return removed ? 1 : 0;
                                                }))))
                        .then(literal("sandbox")
                                .then(literal("enable")
                                        .then(argument("player", EntityArgumentType.player())
                                                .executes(context -> {
                                                    ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
                                                    director().setSandbox(player.getUuid(), true);
                                                    context.getSource().sendFeedback(() ->
                                                                    Text.literal("[Echoes] Sandbox enabled for " + player.getName().getString())
                                                                            .formatted(Formatting.AQUA),
                                                            true);
                                                    return 1;
                                                })))
                                .then(literal("disable")
                                        .then(argument("player", EntityArgumentType.player())
                                                .executes(context -> {
                                                    ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
                                                    director().setSandbox(player.getUuid(), false);
                                                    context.getSource().sendFeedback(() ->
                                                                    Text.literal("[Echoes] Sandbox disabled for " + player.getName().getString())
                                                                            .formatted(Formatting.AQUA),
                                                            true);
                                                    return 1;
                                                }))))
                        .then(literal("migrate")
                                .then(literal("preview")
                                        .executes(context -> {
                                            MigrationResult result = migration().preview();
                                            return reportMigration(context.getSource(), result, false);
                                        }))
                                .then(literal("apply")
                                        .executes(context -> {
                                            MigrationResult result = migration().apply();
                                            return reportMigration(context.getSource(), result, true);
                                        })))
                        .then(literal("feed")
                                .executes(context -> showFeed(context.getSource(), 5))
                                .then(argument("limit", IntegerArgumentType.integer(1, 20))
                                        .executes(context -> {
                                            int limit = IntegerArgumentType.getInteger(context, "limit");
                                            return showFeed(context.getSource(), limit);
                                        })))
                        .then(literal("config")
                                .then(literal("reload")
                                        .executes(context -> {
                                            reloadConfig(context.getSource());
                                            return 1;
                                        }))
                                .then(literal("intensity")
                                        .then(argument("value", DoubleArgumentType.doubleArg(0.1, 3.0))
                                                .executes(context -> {
                                                    double value = DoubleArgumentType.getDouble(context, "value");
                                                    setIntensity(context.getSource(), value);
                                                    return 1;
                                                })))
                                .then(literal("shrine")
                                        .then(literal("enable").executes(context -> {
                                            setShrine(context.getSource(), true);
                                            return 1;
                                        }))
                                        .then(literal("disable").executes(context -> {
                                            setShrine(context.getSource(), false);
                                            return 1;
                                        })))
                                .then(literal("module")
                                        .then(argument("module", IdentifierArgumentType.identifier())
                                                .then(literal("enable").executes(context -> {
                                                    Identifier id = IdentifierArgumentType.getIdentifier(context, "module");
                                                    setModule(context.getSource(), id, true);
                                                    return 1;
                                                }))
                                                .then(literal("disable").executes(context -> {
                                                    Identifier id = IdentifierArgumentType.getIdentifier(context, "module");
                                                    setModule(context.getSource(), id, false);
                                                    return 1;
                                                })))
                                )
                                .then(literal("menu")
                                        .executes(context -> openConfigMenu(context.getSource())))
                        )
                        .then(literal("pause")
                                .executes(context -> pauseDirector(context.getSource())))
                        .then(literal("resume")
                                .executes(context -> resumeDirector(context.getSource())))
                        .then(literal("audit")
                                .executes(context -> showAudit(context.getSource(), 5))
                                .then(argument("limit", IntegerArgumentType.integer(1, 20))
                                        .executes(context -> showAudit(context.getSource(), IntegerArgumentType.getInteger(context, "limit")))))
                        .then(literal("test")
                                .executes(context -> listScenarios(context.getSource()))
                                .then(argument("scenario", IdentifierArgumentType.identifier())
                                        .executes(context -> runScenario(context.getSource(), IdentifierArgumentType.getIdentifier(context, "scenario")))))
        );
    }

    private static void sendSnapshot(ServerCommandSource source) {
        SuspicionSnapshot snapshot = Herobrine.suspicionTracker().snapshot();
        if (snapshot.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] No suspicion data recorded yet.").formatted(Formatting.GRAY), false);
            return;
        }

        boolean paused = director().isPaused();
        StringBuilder builder = new StringBuilder("[Echoes] Modules=")
                .append(director().moduleIds().size())
                .append(" | Players=")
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

        builder.append(" | Director=").append(paused ? "paused" : "active");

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

    private static EncounterDirector director() {
        return Herobrine.encounterDirector();
    }

    private static EncounterPersona parsePersona(String value) {
        try {
            return EncounterPersona.fromString(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown persona '" + value + "'");
        }
    }

    private static int triggerModule(ServerCommandSource source, Identifier identifier, ServerPlayerEntity player) {
        EncounterContext context = new EncounterContext(
                source.getServer(),
                player,
                source,
                player != null ? director().resolvePersona(player.getUuid()) : EncounterPersona.WATCHER,
                player != null && director().isSandbox(player.getUuid())
        );
        boolean success = director().trigger(identifier, context);
        if (!success) {
            source.sendFeedback(() ->
                            Text.literal("[Echoes] Encounter module '" + identifier + "' not found.").formatted(Formatting.RED),
                    false);
            return 0;
        }
        return 1;
    }

    private static FogMigrationService migration() {
        return Herobrine.fogMigrationService();
    }

    private static ConfigService config() {
        return Herobrine.configService();
    }

    private static int showFeed(ServerCommandSource source, int limit) {
        var records = director().recentManifestations(limit);
        if (records.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] No manifestations recorded yet.").formatted(Formatting.GRAY), false);
            return 0;
        }
        source.sendFeedback(() -> Text.literal("[Echoes] Showing last " + Math.min(limit, records.size()) + " manifestation(s):").formatted(Formatting.AQUA), false);
        records.forEach(record -> {
            String line = "#" + record.sequence() + " " + record.moduleId() +
                    " persona=" + record.persona().name().toLowerCase(Locale.US) +
                    (record.sandbox() ? " [sandbox]" : "") +
                    " actor=" + record.actor() +
                    " t=" + record.gameTime();
            source.sendFeedback(() -> Text.literal("  " + line).formatted(Formatting.DARK_GRAY), false);
        });
        return 1;
    }

    private static int reportMigration(ServerCommandSource source, MigrationResult result, boolean applied) {
        Formatting color = result.success() ? (applied ? Formatting.GREEN : Formatting.AQUA) : Formatting.RED;
        source.sendFeedback(() ->
                        Text.literal("[Echoes] Migration " + (result.success() ? "success" : "failure") + ": " + result.message())
                                .formatted(color),
                true);

        result.profileOptional().ifPresent(profile -> {
            StringBuilder detail = new StringBuilder("  suspicion_multiplier=")
                    .append(format(profile.suspicionMultiplier()));
            if (!profile.personaWeights().isEmpty()) {
                detail.append(" persona_weights=")
                        .append(profile.personaWeights().entrySet().stream()
                                .map(entry -> entry.getKey().name().toLowerCase(Locale.US) + "=" + format(entry.getValue()))
                                .collect(Collectors.joining(",")));
            }
            source.sendFeedback(() -> Text.literal(detail.toString()).formatted(Formatting.DARK_AQUA), false);
        });

        if (!result.warnings().isEmpty()) {
            result.warnings().forEach(warning ->
                    source.sendFeedback(() -> Text.literal("  warning: " + warning).formatted(Formatting.YELLOW), false));
        }

        return result.success() ? 1 : 0;
    }

    private static void reloadConfig(ServerCommandSource source) {
        config().reload();
        source.sendFeedback(() -> Text.literal("[Echoes] Config reloaded from disk.").formatted(Formatting.AQUA), true);
    }

    private static void setIntensity(ServerCommandSource source, double value) {
        config().update(cfg -> cfg.setGlobalIntensity(value));
        source.sendFeedback(() -> Text.literal("[Echoes] Global intensity set to " + format(value)).formatted(Formatting.GREEN), true);
    }

    private static void setShrine(ServerCommandSource source, boolean enabled) {
        config().update(cfg -> cfg.setShrineEnabled(enabled));
        source.sendFeedback(() -> Text.literal("[Echoes] Shrine ritual " + (enabled ? "enabled" : "disabled")).formatted(Formatting.GREEN), true);
    }

    private static void setModule(ServerCommandSource source, Identifier identifier, boolean enabled) {
        config().update(cfg -> cfg.moduleToggles().put(identifier.toString(), enabled));
        source.sendFeedback(() -> Text.literal("[Echoes] Module " + identifier + " set to " + (enabled ? "enabled" : "disabled")).formatted(Formatting.GREEN), true);
    }

    private static int openConfigMenu(ServerCommandSource source) {
        if (!(source.getEntity() instanceof ServerPlayerEntity player)) {
            source.sendError(Text.literal("[Echoes] Only players can open the config menu."));
            return 0;
        }
        var config = config().config();
        source.sendFeedback(() -> Text.literal("=== Echoes Config ===").formatted(Formatting.GOLD), false);

        double currentIntensity = config.globalIntensity();
        double min = 0.1;
        double max = 2.5;
        double step = 0.1;
        double decrease = Math.max(min, Math.round((currentIntensity - step) * 100.0) / 100.0);
        double increase = Math.min(max, Math.round((currentIntensity + step) * 100.0) / 100.0);

        source.sendFeedback(() -> Text.literal("Intensity: " + format(currentIntensity) +
                " (use /echoes config intensity <value>, step ±0.1)").formatted(Formatting.AQUA), false);

        source.sendFeedback(() -> Text.literal("Shrine rituals: " + (config.shrineEnabled() ? "ENABLED" : "DISABLED") +
                " (toggle with /echoes config shrine enable|disable)").formatted(config.shrineEnabled() ? Formatting.GREEN : Formatting.RED), false);

        source.sendFeedback(() -> Text.literal("Modules:").formatted(Formatting.AQUA), false);
        Herobrine.encounterDirector().moduleIds().stream()
                .sorted(Identifier::compareTo)
                .forEach(id -> {
                    boolean enabled = config().isModuleEnabled(id.toString());
                    Text line = Text.literal(" - " + id + ": " + (enabled ? "ENABLED" : "DISABLED") +
                            " (/echoes config module " + id + " " + (enabled ? "disable" : "enable") + ")")
                            .formatted(enabled ? Formatting.GREEN : Formatting.RED);
                    source.sendFeedback(() -> line, false);
                });

        source.sendFeedback(() -> Text.literal("Use the listed commands to adjust values; changes persist immediately.")
                .formatted(Formatting.DARK_GRAY), false);
        return 1;
    }

    private static int pauseDirector(ServerCommandSource source) {
        if (director().isPaused()) {
            source.sendFeedback(() -> Text.literal("[Echoes] Director already paused.").formatted(Formatting.YELLOW), false);
            return 0;
        }
        director().pause(source.getName());
        source.sendFeedback(() -> Text.literal("[Echoes] Director paused.").formatted(Formatting.GOLD), true);
        return 1;
    }

    private static int resumeDirector(ServerCommandSource source) {
        if (!director().isPaused()) {
            source.sendFeedback(() -> Text.literal("[Echoes] Director already active.").formatted(Formatting.YELLOW), false);
            return 0;
        }
        director().resume(source.getName());
        source.sendFeedback(() -> Text.literal("[Echoes] Director resumed.").formatted(Formatting.GOLD), true);
        return 1;
    }

    private static int showAudit(ServerCommandSource source, int limit) {
        var events = director().recentAuditLog(limit);
        if (events.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] No audit entries recorded yet.").formatted(Formatting.GRAY), false);
            return 0;
        }
        source.sendFeedback(() -> Text.literal("[Echoes] Recent audit entries:").formatted(Formatting.AQUA), false);
        events.forEach(entry -> {
            String time = AUDIT_FORMATTER.format(Instant.ofEpochMilli(entry.timestamp()));
            Text line = Text.literal(" - [" + time + "] " + entry.actor() + " -> " + entry.action())
                    .formatted(Formatting.DARK_GRAY);
            source.sendFeedback(() -> line, false);
        });
        return 1;
    }

    private static int listScenarios(ServerCommandSource source) {
        if (TestScenarioRegistry.all().isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] No test scenarios registered.").formatted(Formatting.GRAY), false);
            return 0;
        }
        source.sendFeedback(() -> Text.literal("[Echoes] Available scenarios:").formatted(Formatting.AQUA), false);
        TestScenarioRegistry.all().keySet().forEach(id ->
                source.sendFeedback(() -> Text.literal(" - " + id).formatted(Formatting.DARK_GRAY), false));
        return 1;
    }

    private static int runScenario(ServerCommandSource source, Identifier id) {
        return TestScenarioRegistry.get(id)
                .map(scenario -> {
                    try {
                        scenario.run(source);
                        source.sendFeedback(() -> Text.literal("[Echoes] Scenario " + id + " executed.").formatted(Formatting.GREEN), false);
                        return 1;
                    } catch (CommandSyntaxException e) {
                        source.sendError(Text.literal(e.getMessage()));
                        return 0;
                    }
                })
                .orElseGet(() -> {
                    source.sendError(Text.literal("[Echoes] Scenario '" + id + "' not found."));
                    return 0;
                });
    }

    public static void bootstrap() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }
}
