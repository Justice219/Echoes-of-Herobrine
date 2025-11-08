package org.justice2x.herobrine.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.audit.AuditLogService;
import org.justice2x.herobrine.config.ConfigService;
import org.justice2x.herobrine.encounter.EncounterContext;
import org.justice2x.herobrine.encounter.EncounterDirector;
import org.justice2x.herobrine.encounter.EncounterPhase;
import org.justice2x.herobrine.encounter.EncounterPersona;
import org.justice2x.herobrine.migration.FogMigrationService;
import org.justice2x.herobrine.migration.MigrationResult;
import org.justice2x.herobrine.ritual.RitualDefinition;
import org.justice2x.herobrine.suspicion.PlayerSuspicionDetail;
import org.justice2x.herobrine.suspicion.SuspicionEvent;
import org.justice2x.herobrine.suspicion.SuspicionSnapshot;
import org.justice2x.herobrine.telemetry.PerformanceTelemetry;
import org.justice2x.herobrine.testing.TestScenarioRegistry;
import org.justice2x.herobrine.util.BlockTemplate;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.List;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import java.util.Comparator;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Hosts the `/echoes` command hierarchy used by QA, admins, and automated tests.
 */
public final class EchoesCommand {

    private static final DateTimeFormatter AUDIT_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private static final Identifier CANONICAL_SHRINE_ID = Identifier.of(Herobrine.MOD_ID, "echoes/rituals/canonical_shrine");

    private EchoesCommand() {
    }

    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                literal("echoes")
                        .then(literal("settings")
                                .executes(context -> openPlayerSettings(context.getSource())))
                        .then(literal("status").requires(EchoesCommand::isAdmin)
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
                        .then(literal("suspicion").requires(EchoesCommand::isAdmin)
                                .executes(context -> showCallerSuspicion(context.getSource()))
                                .then(literal("player")
                                        .then(argument("player", EntityArgumentType.player())
                                                .executes(context -> {
                                                    ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
                                                    return showSpecificPlayerSuspicion(context.getSource(), player.getUuid());
                                                })))
                                .then(literal("report")
                                        .executes(context -> showSuspicionReport(context.getSource())))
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
                        .then(literal("trigger").requires(EchoesCommand::isAdmin)
                                .then(literal("list")
                                        .executes(context -> listTriggers(context.getSource(), null))
                                        .then(argument("player", EntityArgumentType.player())
                                                .executes(context -> listTriggers(context.getSource(),
                                                        EntityArgumentType.getPlayer(context, "player")))))
                                .then(argument("module", StringArgumentType.word())
                                        .suggests(EchoesCommand::suggestModules)
                                        .executes(context -> {
                                            String token = StringArgumentType.getString(context, "module");
                                            Identifier module = resolveModule(token);
                                            if (module == null) {
                                                context.getSource().sendError(Text.literal("[Echoes] Module '" + token + "' not found."));
                                                return 0;
                                            }
                                            return triggerModule(context.getSource(), module, null);
                                        })
                                        .then(argument("player", EntityArgumentType.player())
                                                .executes(context -> {
                                                    String token = StringArgumentType.getString(context, "module");
                                                    Identifier module = resolveModule(token);
                                                    if (module == null) {
                                                        context.getSource().sendError(Text.literal("[Echoes] Module '" + token + "' not found."));
                                                        return 0;
                                                    }
                                                    ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
                                                    return triggerModule(context.getSource(), module, player);
                                                }))))
                        .then(literal("manifest").requires(EchoesCommand::isAdmin)
                                .then(literal("list")
                                        .executes(context -> listManifestations(context.getSource()))
                                )
                                .then(literal("info")
                                        .then(argument("module", IdentifierArgumentType.identifier())
                                                .executes(context -> showManifestation(context.getSource(),
                                                        IdentifierArgumentType.getIdentifier(context, "module")))
                                        ))
                        )
                        .then(literal("debug").requires(EchoesCommand::isAdmin)
                                .then(literal("hud")
                                        .then(literal("on")
                                                .executes(context -> toggleDebugHud(context.getSource(), context.getSource().getPlayerOrThrow(), true))
                                                .then(argument("player", EntityArgumentType.player())
                                                        .executes(context -> toggleDebugHud(context.getSource(),
                                                                EntityArgumentType.getPlayer(context, "player"), true))))
                                        .then(literal("off")
                                                .executes(context -> toggleDebugHud(context.getSource(), context.getSource().getPlayerOrThrow(), false))
                                                .then(argument("player", EntityArgumentType.player())
                                                        .executes(context -> toggleDebugHud(context.getSource(),
                                                                EntityArgumentType.getPlayer(context, "player"), false))))))
                        .then(literal("journal").requires(EchoesCommand::isAdmin)
                                .executes(context -> openJournal(context.getSource()))
                        )
                        .then(literal("persona").requires(EchoesCommand::isAdmin)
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
                        .then(literal("sandbox").requires(EchoesCommand::isAdmin)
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
                        .then(literal("migrate").requires(EchoesCommand::isAdmin)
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
                        .then(literal("ritual").requires(EchoesCommand::isAdmin)
                                .then(literal("spawn")
                                        .executes(context -> spawnRitualTemplate(context.getSource(), CANONICAL_SHRINE_ID, null))
                                        .then(argument("ritual", IdentifierArgumentType.identifier())
                                                .executes(context -> spawnRitualTemplate(
                                                        context.getSource(),
                                                        IdentifierArgumentType.getIdentifier(context, "ritual"),
                                                        null))
                                                .then(argument("pos", BlockPosArgumentType.blockPos())
                                                        .executes(context -> spawnRitualTemplate(
                                                                context.getSource(),
                                                                IdentifierArgumentType.getIdentifier(context, "ritual"),
                                                                BlockPosArgumentType.getLoadedBlockPos(context, "pos")))))))
                        .then(literal("shrine").requires(EchoesCommand::isAdmin)
                                .then(literal("spawn")
                                        .executes(context -> spawnRitualTemplate(context.getSource(), CANONICAL_SHRINE_ID, null))
                                        .then(argument("pos", BlockPosArgumentType.blockPos())
                                                .executes(context -> spawnRitualTemplate(
                                                        context.getSource(),
                                                        CANONICAL_SHRINE_ID,
                                                        BlockPosArgumentType.getLoadedBlockPos(context, "pos"))))))
                        .then(literal("structure").requires(EchoesCommand::isAdmin)
                                .then(literal("list")
                                        .executes(context -> listStructures(context.getSource())))
                                .then(literal("locate")
                                        .then(argument("id", StringArgumentType.word())
                                                .suggests(EchoesCommand::suggestEchoStructures)
                                                .executes(context -> {
                                                    Identifier id = normalizeStructureId(StringArgumentType.getString(context, "id"));
                                                    return locateStructure(context.getSource(), id);
                                                }))))
                        .then(literal("feed").requires(EchoesCommand::isAdmin)
                                .executes(context -> showFeed(context.getSource(), 5))
                                .then(argument("limit", IntegerArgumentType.integer(1, 20))
                                        .executes(context -> {
                                            int limit = IntegerArgumentType.getInteger(context, "limit");
                                            return showFeed(context.getSource(), limit);
                                        })))
                        .then(literal("config").requires(EchoesCommand::isAdmin)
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
                        .then(literal("pause").requires(EchoesCommand::isAdmin)
                                .executes(context -> pauseDirector(context.getSource())))
                        .then(literal("resume").requires(EchoesCommand::isAdmin)
                                .executes(context -> resumeDirector(context.getSource())))
                        .then(literal("setstate").requires(EchoesCommand::isAdmin)
                                .then(argument("phase", StringArgumentType.word())
                                        .suggests((context, builder) -> CommandSource.suggestMatching(
                                                Arrays.stream(EncounterPhase.values()).map(EncounterPhase::id),
                                                builder))
                                        .executes(context -> {
                                            EncounterPhase phase = EncounterPhase.fromString(StringArgumentType.getString(context, "phase"));
                                            if (phase == null) {
                                                context.getSource().sendError(Text.literal("[Echoes] Unknown phase '" + StringArgumentType.getString(context, "phase") + "'."));
                                                return 0;
                                            }
                                            return setDirectorState(context.getSource(), phase);
                                        })))
                        .then(literal("audit").requires(EchoesCommand::isAdmin)
                                .executes(context -> showAudit(context.getSource(), 5))
                                .then(argument("limit", IntegerArgumentType.integer(1, 20))
                                        .executes(context -> showAudit(context.getSource(), IntegerArgumentType.getInteger(context, "limit")))))
                        .then(literal("perf").requires(EchoesCommand::isAdmin)
                                .then(literal("dump").executes(context -> dumpPerf(context.getSource()))))
                        .then(literal("test").requires(EchoesCommand::isAdmin)
                                .executes(context -> openTestMenu(context.getSource()))
                                .then(literal("gui").executes(context -> openTestMenu(context.getSource())))
                                .then(argument("scenario", IdentifierArgumentType.identifier())
                                        .executes(context -> runScenario(context.getSource(), IdentifierArgumentType.getIdentifier(context, "scenario"))))
                ));
        attachLocateHook(dispatcher);
    }

    private static int showCallerSuspicion(ServerCommandSource source) {
        if (source.getEntity() instanceof ServerPlayerEntity player) {
            sendPlayerStatus(source, player.getUuid());
            return 1;
        }
        source.sendFeedback(() -> Text.literal("[Echoes] Run this as a player or use /echoes suspicion player <name>.").formatted(Formatting.GRAY), false);
        return 0;
    }

    private static int showSpecificPlayerSuspicion(ServerCommandSource source, java.util.UUID playerId) {
        sendPlayerStatus(source, playerId);
        return 1;
    }

    private static int showSuspicionReport(ServerCommandSource source) {
        sendSnapshot(source);
        var config = Herobrine.configService().config();
        StringBuilder builder = new StringBuilder("  vars: globalIntensity=")
                .append(format(config.globalIntensity()))
                .append(", shrineEnabled=").append(config.shrineEnabled())
                .append(", moduleToggles=").append(config.moduleToggles().size())
                .append(", webhooks=").append(config.webhookEndpoints().size());
        source.sendFeedback(() -> Text.literal(builder.toString()).formatted(Formatting.DARK_AQUA), false);
        return 1;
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
        builder.append(" | State=").append(director().phase().displayName());
        var claimAdapters = Herobrine.claimService().activeAdapters();
        builder.append(" | Claims=").append(claimAdapters.isEmpty() ? "none" : String.join(",", claimAdapters));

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

    private static int openPlayerSettings(ServerCommandSource source) {
        if (!(source.getEntity() instanceof ServerPlayerEntity player)) {
            source.sendError(Text.translatable("command.echoes.settings.players_only"));
            return 0;
        }
        Herobrine.playerSettings().sync(player, true);
        source.sendFeedback(() -> Text.translatable("command.echoes.settings.opened"), false);
        return 1;
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private static String formatEvent(SuspicionEvent event) {
        return "t=" + event.gameTime() + " Δ" + format(event.delta()) + " → " + format(event.resultingValue()) + " (" + event.reason() + ")";
    }

    private static void attachLocateHook(CommandDispatcher<ServerCommandSource> dispatcher) {
        var node = dispatcher.getRoot().getChild("locate");
        if (!(node instanceof LiteralCommandNode<ServerCommandSource> locateNode)) {
            return;
        }
        locateNode.addChild(
                literal("herobrine")
                        .requires(EchoesCommand::isAdmin)
                        .then(argument("id", StringArgumentType.word())
                                .suggests(EchoesCommand::suggestEchoStructures)
                                .executes(context -> {
                                    Identifier id = normalizeStructureId(StringArgumentType.getString(context, "id"));
                                    if (id == null) {
                                        context.getSource().sendError(Text.literal("[Echoes] Invalid structure id."));
                                        return 0;
                                    }
                                    return locateStructure(context.getSource(), id);
                                }))
                        .build()
        );
    }

    private static CompletableFuture<Suggestions> suggestEchoStructures(CommandContext<ServerCommandSource> context, SuggestionsBuilder builder) {
        Herobrine.structureManager().definitionIds().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .forEach(id -> {
                    builder.suggest(id.toString());
                    builder.suggest(shortStructureName(id));
                });
        return builder.buildFuture();
    }

    private static int locateStructure(ServerCommandSource source, Identifier id) {
        if (id == null) {
            source.sendError(Text.literal("[Echoes] Unknown structure id."));
            return 0;
        }
        ServerWorld world = source.getWorld();
        BlockPos origin = BlockPos.ofFloored(source.getPosition());
        return Herobrine.structureManager().locateNearest(id, world, origin)
                .map(marker -> {
                    double distance = Math.sqrt(marker.pos().getSquaredDistance(origin));
                    Text msg = Text.literal(String.format("[Echoes] Nearest %s at %s (%s, %.1f blocks).",
                                    id,
                                    formatBlockPos(marker.pos()),
                                    marker.world().getValue(),
                                    distance))
                            .formatted(Formatting.GOLD);
                    source.sendFeedback(() -> msg, false);
                    return 1;
                })
                .orElseGet(() -> {
                    source.sendError(Text.literal("[Echoes] No recorded placement for " + id + " in this dimension yet."));
                    return 0;
                });
    }

    private static String formatBlockPos(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static int listStructures(ServerCommandSource source) {
        var ids = Herobrine.structureManager().definitionIds();
        if (ids.isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] No structure definitions loaded.").formatted(Formatting.GRAY), false);
            return 1;
        }
        source.sendFeedback(() -> Text.literal("[Echoes] Known structures:").formatted(Formatting.AQUA), false);
        ids.stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .forEach(id -> source.sendFeedback(
                        () -> Text.literal(" - " + shortStructureName(id) + " (" + id + ")").formatted(Formatting.DARK_AQUA),
                        false));
        return 1;
    }

    private static Identifier normalizeStructureId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        List<Identifier> ids = Herobrine.structureManager().definitionIds();
        if (ids.isEmpty()) {
            return null;
        }
        Identifier parsed = Identifier.tryParse(trimmed);
        Identifier exact = matchStructureId(ids, parsed);
        if (exact != null) {
            return exact;
        }
        Identifier coerced = parsed == null ? null : Identifier.tryParse(Herobrine.MOD_ID + ":" + ensureStructurePath(parsed.getPath()));
        exact = matchStructureId(ids, coerced);
        if (exact != null) {
            return exact;
        }
        String token = sanitizeStructureToken(trimmed);
        Identifier tokenMatch = findByToken(ids, token);
        if (tokenMatch != null) {
            return tokenMatch;
        }
        if (!token.endsWith(".json")) {
            token += ".json";
        }
        String fallbackPath = ensureStructurePath(token);
        Identifier fallback = Identifier.tryParse(Herobrine.MOD_ID + ":" + fallbackPath);
        return matchStructureId(ids, fallback);
    }

    private static Identifier matchStructureId(List<Identifier> ids, Identifier candidate) {
        if (candidate == null) {
            return null;
        }
        return ids.stream().filter(candidate::equals).findFirst().orElse(null);
    }

    private static Identifier findByToken(List<Identifier> ids, String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return ids.stream()
                .filter(id -> matchesToken(id, token))
                .findFirst()
                .orElse(null);
    }

    private static boolean matchesToken(Identifier id, String token) {
        String path = id.getPath();
        if (path.equalsIgnoreCase(token)) {
            return true;
        }
        String shortName = shortStructureName(id);
        if (shortName.equalsIgnoreCase(token)) {
            return true;
        }
        String strippedToken = stripJsonSuffix(token);
        return stripJsonSuffix(shortName).equalsIgnoreCase(strippedToken);
    }

    private static String stripJsonSuffix(String value) {
        if (value == null) {
            return "";
        }
        return value.endsWith(".json") ? value.substring(0, value.length() - 5) : value;
    }

    private static String sanitizeStructureToken(String raw) {
        String token = raw.replace('\\', '/').trim();
        int colon = token.indexOf(':');
        if (colon >= 0) {
            token = token.substring(colon + 1);
        }
        int marker = token.indexOf("echoes/structures/");
        if (marker >= 0) {
            token = token.substring(marker + "echoes/structures/".length());
        }
        int slash = token.lastIndexOf('/');
        if (slash >= 0) {
            token = token.substring(slash + 1);
        }
        return token;
    }

    private static String ensureStructurePath(String path) {
        String normalized = path.replace('\\', '/').trim();
        if (!normalized.endsWith(".json")) {
            normalized = normalized + ".json";
        }
        if (normalized.startsWith("echoes/structures/")) {
            return normalized;
        }
        int idx = normalized.indexOf("structures/");
        if (idx >= 0) {
            return "echoes/" + normalized.substring(idx);
        }
        int lastSlash = normalized.lastIndexOf('/');
        if (lastSlash >= 0) {
            normalized = normalized.substring(lastSlash + 1);
        }
        return "echoes/structures/" + normalized;
    }

    private static String shortStructureName(Identifier id) {
        String path = id.getPath();
        int idx = path.lastIndexOf('/');
        return idx >= 0 ? path.substring(idx + 1) : path;
    }

    private static EncounterDirector director() {
        return Herobrine.encounterDirector();
    }

    private static CompletableFuture<Suggestions> suggestModules(CommandContext<ServerCommandSource> context,
                                                                 SuggestionsBuilder builder) {
        var director = director();
        Stream<String> identifiers = director.moduleIds().stream().map(Identifier::toString);
        Stream<String> aliases = director.aliases().stream();
        return CommandSource.suggestMatching(Stream.concat(identifiers, aliases).distinct().toList(), builder);
    }

    private static Identifier resolveModule(String token) {
        return director().moduleByKey(token).orElse(null);
    }

    private static boolean isAdmin(ServerCommandSource source) {
        return source.hasPermissionLevel(2);
    }

    private static EncounterPersona parsePersona(String value) {
        try {
            return EncounterPersona.fromString(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown persona '" + value + "'");
        }
    }

    private static int triggerModule(ServerCommandSource source, Identifier identifier, ServerPlayerEntity player) {
        if (director().definition(identifier).isEmpty()) {
            source.sendError(Text.literal("[Echoes] Encounter module '" + identifier + "' not found."));
            return 0;
        }
        EncounterContext context = new EncounterContext(
                source.getServer(),
                player,
                source,
                player != null ? director().resolvePersona(player.getUuid()) : EncounterPersona.WATCHER,
                player != null && director().isSandbox(player.getUuid())
        );
        return director().trigger(identifier, context) ? 1 : 0;
    }

    private static int listTriggers(ServerCommandSource source, ServerPlayerEntity focusPlayer) {
        var director = director();
        if (director.moduleIds().isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] No manifestation modules registered.").formatted(Formatting.GRAY), false);
            return 0;
        }
        double suspicion = focusPlayer != null ? Herobrine.suspicionTracker().getPlayerSuspicion(focusPlayer.getUuid()) : Double.NaN;
        String header = "[Echoes] Triggerable modules" + (focusPlayer != null
                ? " for " + focusPlayer.getName().getString() + " (suspicion=" + format(suspicion) + ")"
                : "");
        source.sendFeedback(() -> Text.literal(header).formatted(Formatting.AQUA), false);
        director.moduleIds().stream()
                .sorted(Identifier::compareTo)
                .forEach(id -> director.definition(id).ifPresent(definition -> {
                    double min = definition.tuning().minSuspicion();
                    boolean ready = focusPlayer == null || suspicion >= min;
                    Formatting color = focusPlayer == null ? Formatting.DARK_GRAY : (ready ? Formatting.GREEN : Formatting.RED);
                    String prefix = focusPlayer == null ? "- " : (ready ? "✔ " : "✖ ");
                    String handle = definition.commandAlias() == null ? id.toString() : definition.commandAlias();
                    Text line = Text.literal(prefix + handle + " [" + id + "] persona=" + definition.persona().name().toLowerCase(Locale.ROOT) +
                            " min=" + format(min) + " cooldown=" + definition.cooldownTicks() + "t")
                            .formatted(color);
                    source.sendFeedback(() -> line, false);
                }));
        return 1;
    }

    private static int toggleDebugHud(ServerCommandSource source, ServerPlayerEntity target, boolean enabled) {
        if (enabled) {
            Herobrine.debugHud().enable(target);
        } else {
            Herobrine.debugHud().disable(target);
        }
        if (source.getEntity() != target) {
            source.sendFeedback(() -> Text.literal("[Echoes] Debug HUD " + (enabled ? "enabled" : "disabled") +
                            " for " + target.getName().getString() + ".").formatted(Formatting.GREEN),
                    false);
        }
        return 1;
    }

    private static int spawnRitualTemplate(ServerCommandSource source, Identifier ritualId, BlockPos anchor) throws CommandSyntaxException {
        RitualDefinition definition = Herobrine.ritualManager().definitions().get(ritualId);
        if (definition == null) {
            source.sendError(Text.literal("[Echoes] Ritual '" + ritualId + "' not found.").formatted(Formatting.RED));
            return 0;
        }
        ServerWorld world = source.getWorld();
        if (!definition.supportsDimension(world)) {
            source.sendError(Text.literal("[Echoes] Ritual '" + ritualId + "' cannot spawn in this dimension.").formatted(Formatting.RED));
            return 0;
        }
        BlockPos origin = anchor != null ? anchor : source.getPlayerOrThrow().getBlockPos();
        BlockTemplate template = definition.template();
        if (!template.canPlace(world, origin)) {
            source.sendError(Text.literal("[Echoes] Cannot place ritual '" + ritualId + "' at " + origin + "; space is blocked or protected.").formatted(Formatting.RED));
            return 0;
        }
        template.place(world, origin);
        source.sendFeedback(() -> Text.literal("[Echoes] Spawned ritual '" + ritualId + "' at " +
                        origin.getX() + " " + origin.getY() + " " + origin.getZ() + ".")
                .formatted(Formatting.GOLD), true);
        return 1;
    }

    private static int listManifestations(ServerCommandSource source) {
        var director = director();
        if (director.moduleIds().isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes] No manifestation modules registered.").formatted(Formatting.GRAY), false);
            return 0;
        }
        source.sendFeedback(() -> Text.literal("[Echoes] Registered manifestations:").formatted(Formatting.AQUA), false);
        director.moduleIds().stream()
                .sorted(Identifier::compareTo)
                .forEach(id -> director.definition(id).ifPresent(definition -> {
                    String tags = definition.tuning().tags().isEmpty()
                            ? "-"
                            : String.join(", ", definition.tuning().tags());
                    Text line = Text.literal(" - " + id + " persona=" + definition.persona().name().toLowerCase(Locale.ROOT) +
                            ", cooldown=" + definition.cooldownTicks() + "t, suspicionΔ=" + format(definition.tuning().suspicionDelta()) +
                            ", tags=[" + tags + "]")
                            .formatted(Formatting.DARK_GRAY);
                    source.sendFeedback(() -> line, false);
                }));
        return 1;
    }

    private static int showManifestation(ServerCommandSource source, Identifier identifier) {
        return director().definition(identifier)
                .map(definition -> {
                    source.sendFeedback(() -> Text.literal("[Echoes] Manifestation " + identifier).formatted(Formatting.AQUA), false);
                    source.sendFeedback(() -> Text.literal(" persona=" + definition.persona() +
                                    " weight=" + format(definition.weight()) +
                                    " cooldown=" + definition.cooldownTicks() + " ticks" +
                                    " duration=" + definition.tuning().durationTicks() + " ticks")
                            .formatted(Formatting.DARK_GRAY), false);
                    source.sendFeedback(() -> Text.literal(" suspicionΔ=" + format(definition.tuning().suspicionDelta()) +
                                    " minSuspicion=" + format(definition.tuning().minSuspicion()) +
                                    " sharedVision=" + definition.tuning().sharedVision())
                            .formatted(Formatting.DARK_GRAY), false);
                    source.sendFeedback(() -> Text.literal(" personaTags=" + (definition.tuning().personaTags().isEmpty()
                                    ? "-"
                                    : definition.tuning().personaTags()))
                            .formatted(Formatting.DARK_GRAY), false);
                    source.sendFeedback(() -> Text.literal(" tags=" + (definition.tuning().tags().isEmpty()
                                    ? "-"
                                    : String.join(", ", definition.tuning().tags())))
                            .formatted(Formatting.DARK_GRAY), false);
                    source.sendFeedback(() -> Text.literal(" audio=" + (definition.tuning().audioCues().isEmpty()
                                    ? "-"
                                    : definition.tuning().audioCues()))
                            .formatted(Formatting.DARK_GRAY), false);
                    source.sendFeedback(() -> Text.literal(" description: " + definition.description()).formatted(Formatting.GRAY), false);
                    return 1;
                })
                .orElseGet(() -> {
                    source.sendFeedback(() -> Text.literal("[Echoes] Manifestation '" + identifier + "' not found.").formatted(Formatting.RED), false);
                    return 0;
                });
    }

    private static int openJournal(ServerCommandSource source) {
        if (!(source.getEntity() instanceof ServerPlayerEntity player)) {
            source.sendError(Text.literal("[Echoes] Only players can open the journal."));
            return 0;
        }
        Herobrine.loreRegistry().sendJournal(player);
        source.sendFeedback(() -> Text.literal("[Echoes] Journal opened.").formatted(Formatting.AQUA), false);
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
        double applied = config().config().globalIntensity();
        Text notice = Text.translatable("command.echoes.config.intensity", source.getName(), format(applied))
                .formatted(Formatting.GOLD);
        source.sendFeedback(() -> notice, true);
        var server = source.getServer();
        if (server != null) {
            server.getPlayerManager().broadcast(notice, false);
            Herobrine.playerSettings().syncAll(server, false);
        }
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
            var config = config().config();
            source.sendFeedback(() -> Text.translatable("screen.echoes.config.title").formatted(Formatting.GOLD), false);
            source.sendFeedback(() -> Text.translatable("screen.echoes.config.intensity_line", format(config.globalIntensity()))
                    .formatted(Formatting.AQUA), false);
            Text shrineState = config.shrineEnabled() ? Text.translatable("options.on") : Text.translatable("options.off");
            source.sendFeedback(() -> Text.translatable("screen.echoes.config.shrine", shrineState)
                    .formatted(config.shrineEnabled() ? Formatting.GREEN : Formatting.RED), false);
            source.sendFeedback(() -> Text.translatable("screen.echoes.config.webhooks", config.webhookEndpoints().size())
                    .formatted(Formatting.DARK_AQUA), false);
            source.sendFeedback(() -> Text.literal("[Echoes] Run this command in-game to open the interactive menu.").formatted(Formatting.GRAY), false);
            return 1;
        }
        Herobrine.sendConfigMenu(player, true);
        source.sendFeedback(() -> Text.translatable("command.echoes.config.opened"), false);
        return 1;
    }

    private static int openTestMenu(ServerCommandSource source) {
        if (!(source.getEntity() instanceof ServerPlayerEntity player)) {
            return listScenarios(source);
        }
        Herobrine.sendTestMenu(player, true);
        source.sendFeedback(() -> Text.translatable("screen.echoes.test.opened"), false);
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

    private static int setDirectorState(ServerCommandSource source, EncounterPhase phase) {
        boolean changed = director().setPhase(phase, source.getName());
        if (!changed) {
            source.sendFeedback(() -> Text.literal("[Echoes] Director already in " + phase.displayName() + " phase.")
                    .formatted(Formatting.YELLOW), false);
            return 0;
        }
        source.sendFeedback(() -> Text.literal("[Echoes] Director state set to " + phase.displayName() + ".")
                .formatted(Formatting.GOLD), true);
        return 1;
    }

    private static int showAudit(ServerCommandSource source, int limit) {
        AuditLogService service = Herobrine.auditLog();
        var events = service.recent(limit);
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

    private static int dumpPerf(ServerCommandSource source) {
        PerformanceTelemetry.PerfSnapshot snapshot = Herobrine.telemetry().snapshot();
        Text encounters = Text.literal("[Echoes Perf] Encounters=" + snapshot.encounterCount() +
                        " success=" + format(snapshot.encounterSuccessRate()) + "%" +
                        " avg=" + format(snapshot.avgEncounterMicros()) + "µs" +
                        " max=" + format(snapshot.maxEncounterMicros()) + "µs")
                .formatted(Formatting.AQUA);
        source.sendFeedback(() -> encounters, false);

        Text suspicion = Text.literal("[Echoes Perf] Suspicion events=" + snapshot.suspicionEvents() +
                        " rate=" + format(snapshot.suspicionPerMinute()) + "/min" +
                        " avgΔ=" + format(snapshot.averageSuspicionDelta()))
                .formatted(Formatting.GRAY);
        source.sendFeedback(() -> suspicion, false);

        if (snapshot.claimBlocks().isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes Perf] Claim blocks=none").formatted(Formatting.DARK_GRAY), false);
        } else {
            String blockSummary = snapshot.claimBlocks().entrySet().stream()
                    .map(entry -> entry.getKey() + "=" + entry.getValue())
                    .collect(Collectors.joining(", "));
            source.sendFeedback(() -> Text.literal("[Echoes Perf] Claim blocks: " + blockSummary).formatted(Formatting.YELLOW), false);
        }

        if (snapshot.heavyModules().isEmpty()) {
            source.sendFeedback(() -> Text.literal("[Echoes Perf] No module timing samples yet.").formatted(Formatting.DARK_GRAY), false);
        } else {
            source.sendFeedback(() -> Text.literal("[Echoes Perf] Hot modules:").formatted(Formatting.GOLD), false);
            snapshot.heavyModules().forEach(sample -> {
                Text line = Text.literal(" - " + sample.moduleId() +
                                " runs=" + sample.executions() +
                                " avg=" + format(sample.avgMicros()) + "µs" +
                                " max=" + format(sample.maxMicros()) + "µs")
                        .formatted(Formatting.GOLD);
                source.sendFeedback(() -> line, false);
            });
        }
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
