package org.justice2x.herobrine.debug;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.EncounterDirector;
import org.justice2x.herobrine.encounter.EncounterPhase;
import org.justice2x.herobrine.net.DebugHudPayload;
import org.justice2x.herobrine.suspicion.PlayerSuspicionDetail;
import org.justice2x.herobrine.suspicion.SuspicionSnapshot;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends lightweight debug HUD payloads to opted-in players.
 */
public final class DebugHudService {

    private final Set<UUID> watchers = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<UUID, NarrativeState> narratives = new ConcurrentHashMap<>();

    public void enable(ServerPlayerEntity player) {
        watchers.add(player.getUuid());
        var context = send(player, true);
        narrate(player, context, ((ServerWorld) player.getEntityWorld()).getTime());
        player.sendMessage(Text.literal("[Echoes] Debug HUD enabled.").formatted(Formatting.AQUA), false);
    }

    public void disable(ServerPlayerEntity player) {
        watchers.remove(player.getUuid());
        narratives.remove(player.getUuid());
        send(player, false);
        player.sendMessage(Text.literal("[Echoes] Debug HUD disabled.").formatted(Formatting.AQUA), false);
    }

    public void remove(UUID playerId) {
        watchers.remove(playerId);
        narratives.remove(playerId);
    }

    public void clear() {
        watchers.clear();
        narratives.clear();
    }

    public boolean isWatching(UUID playerId) {
        return watchers.contains(playerId);
    }

    public void tick(MinecraftServer server, long gameTime) {
        if (watchers.isEmpty() || gameTime % 20 != 0) {
            return;
        }
        watchers.removeIf(uuid -> server.getPlayerManager().getPlayer(uuid) == null);
        for (UUID uuid : watchers) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);
            if (player != null) {
                DebugContext context = send(player, true);
                narrate(player, context, ((ServerWorld) player.getEntityWorld()).getTime());
            }
        }
    }

    private DebugContext send(ServerPlayerEntity player, boolean visible) {
        var tracker = Herobrine.suspicionTracker();
        double playerSuspicion = tracker.getPlayerSuspicion(player.getUuid());
        Optional<PlayerSuspicionDetail> detail = tracker.playerDetails(player.getUuid());
        double lastDelta = detail.flatMap(d -> d.recentEvents().stream().findFirst()).map(event -> event.delta()).orElse(0.0);
        String lastReason = detail.flatMap(d -> d.recentEvents().stream().findFirst()).map(event -> event.reason()).orElse("-");

        SuspicionSnapshot snapshot = tracker.snapshot();
        double playerAvg = snapshot.averagePlayerSuspicion();
        double playerMax = snapshot.maxPlayerSuspicion();
        double chunkAvg = snapshot.averageChunkSuspicion();
        double chunkMax = snapshot.maxChunkSuspicion();
        double baseline = tracker.stageBaseline();

        EncounterDirector director = Herobrine.encounterDirector();
        var phase = director.phase();
        boolean paused = director.isPaused();
        int modules = director.moduleIds().size();
        double intensity = Herobrine.configService().config().globalIntensity();

        ServerWorld world = (ServerWorld) player.getEntityWorld();
        long dayTime = world.getTimeOfDay() % 24000L;
        boolean summoned = Herobrine.isSummoned();
        var stage = Herobrine.corruptionStage(world);
        long days = Herobrine.daysSinceSummon(world);
        var aggression = Herobrine.aggressionScheduler();
        double threshold = aggression.currentThreshold();
        long nextCheck = aggression.ticksUntilNextCheck(world.getTime());

        DebugHudPayload payload = new DebugHudPayload(
                visible,
                playerSuspicion,
                playerAvg,
                playerMax,
                chunkAvg,
                chunkMax,
                intensity,
                phase.displayName(),
                phase.description(),
                paused,
                modules,
                lastDelta,
                lastReason,
                summoned,
                stage.displayName(),
                days,
                dayTime,
                threshold,
                nextCheck,
                aggression.pressure(),
                aggression.eventsToday(),
                aggression.dayLimit(),
                Herobrine.configService().config().corruptionDestructive(),
                baseline
        );
        ServerPlayNetworking.send(player, payload);
        return new DebugContext(phase, days, baseline, playerSuspicion, dayTime);
    }

    private void narrate(ServerPlayerEntity player, DebugContext context, long gameTime) {
        NarrativeState previous = narratives.get(player.getUuid());
        boolean shouldSend = previous == null
                || context.phase() != previous.phase()
                || context.days() != previous.day()
                || Math.abs(context.baseline() - previous.baseline()) >= 0.25
                || Math.abs(context.playerSuspicion() - previous.playerSuspicion()) >= 0.5
                || Math.abs(context.dayTime() - previous.dayTime()) >= 200
                || (gameTime - previous.lastTick()) >= 200;
        if (!shouldSend) {
            return;
        }
        narratives.put(player.getUuid(), new NarrativeState(gameTime, context.phase(), context.days(), context.baseline(), context.playerSuspicion(), context.dayTime()));
        Text message = Text.literal("[Echoes] ").formatted(Formatting.AQUA)
                .append(Text.literal(context.phase().displayName()).formatted(Formatting.AQUA))
                .append(Text.literal(" — " + context.phase().description() + ". ").formatted(Formatting.DARK_AQUA))
                .append(Text.literal("Day " + Math.max(0, context.days())
                        + " @ " + clock(context.dayTime())
                        + ", suspicion " + format(context.playerSuspicion())
                        + " (floor " + format(context.baseline()) + ").").formatted(Formatting.YELLOW));
        player.sendMessage(message, false);
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private record DebugContext(EncounterPhase phase, long days, double baseline, double playerSuspicion, long dayTime) {
    }

    private record NarrativeState(long lastTick, EncounterPhase phase, long day, double baseline, double playerSuspicion, long dayTime) {
    }

    public void announce(MinecraftServer server, Text message) {
        if (watchers.isEmpty()) {
            return;
        }
        for (UUID uuid : watchers) {
            ServerPlayerEntity watcher = server.getPlayerManager().getPlayer(uuid);
            if (watcher != null) {
                watcher.sendMessage(message, false);
            }
        }
    }

    private static String clock(long dayTime) {
        int hour = (int) ((dayTime / 1000L + 6) % 24);
        int minute = (int) ((dayTime % 1000L) * 60 / 1000);
        return String.format(java.util.Locale.US, "%02d:%02d", hour, minute);
    }
}
