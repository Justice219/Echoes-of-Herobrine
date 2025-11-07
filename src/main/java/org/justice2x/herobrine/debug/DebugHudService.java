package org.justice2x.herobrine.debug;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.EncounterDirector;
import org.justice2x.herobrine.net.DebugHudPayload;
import org.justice2x.herobrine.suspicion.PlayerSuspicionDetail;
import org.justice2x.herobrine.suspicion.SuspicionSnapshot;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends lightweight debug HUD payloads to opted-in players.
 */
public final class DebugHudService {

    private final Set<UUID> watchers = ConcurrentHashMap.newKeySet();

    public void enable(ServerPlayerEntity player) {
        watchers.add(player.getUuid());
        send(player, true);
        player.sendMessage(Text.literal("[Echoes] Debug HUD enabled.").formatted(Formatting.AQUA), false);
    }

    public void disable(ServerPlayerEntity player) {
        watchers.remove(player.getUuid());
        send(player, false);
        player.sendMessage(Text.literal("[Echoes] Debug HUD disabled.").formatted(Formatting.AQUA), false);
    }

    public void remove(UUID playerId) {
        watchers.remove(playerId);
    }

    public void clear() {
        watchers.clear();
    }

    public void tick(MinecraftServer server, long gameTime) {
        if (watchers.isEmpty() || gameTime % 20 != 0) {
            return;
        }
        watchers.removeIf(uuid -> server.getPlayerManager().getPlayer(uuid) == null);
        for (UUID uuid : watchers) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);
            if (player != null) {
                send(player, true);
            }
        }
    }

    private void send(ServerPlayerEntity player, boolean visible) {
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

        EncounterDirector director = Herobrine.encounterDirector();
        var phase = director.phase();
        boolean paused = director.isPaused();
        int modules = director.moduleIds().size();
        double intensity = Herobrine.configService().config().globalIntensity();

        DebugHudPayload payload = new DebugHudPayload(
                visible,
                playerSuspicion,
                playerAvg,
                playerMax,
                chunkAvg,
                chunkMax,
                intensity,
                phase.displayName(),
                paused,
                modules,
                lastDelta,
                lastReason
        );
        ServerPlayNetworking.send(player, payload);
    }
}
