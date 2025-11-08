package org.justice2x.herobrine.suspicion;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ChunkPos;
import org.justice2x.herobrine.Herobrine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central store for all Herobrine suspicion values (players, chunks, structures).
 * <p>
 * This module is intentionally framework-free so it can be reused in commands, tests, or future services.
 */
public final class SuspicionTracker {

    private static final double MIN_SUSPICION = 0.0;
    private static final double MAX_SUSPICION = 100.0;
    private static final double DECAY_PER_SECOND = 0.02; // baseline decay back to calm
    private static final double BASELINE_GROWTH_PER_SECOND = 0.35;
    private static final int HISTORY_LIMIT = 10;

    private final Map<UUID, SuspicionLedger> playerSuspicion = new ConcurrentHashMap<>();
    private final Map<WorldAnchor, SuspicionLedger> chunkSuspicion = new ConcurrentHashMap<>();
    private final Map<Identifier, SuspicionLedger> structureSuspicion = new ConcurrentHashMap<>();
    private volatile double lastStageBaseline = MIN_SUSPICION;

    public void purge() {
        playerSuspicion.clear();
        chunkSuspicion.clear();
        structureSuspicion.clear();
    }

    public void tick(long gameTime) {
        double baseline = computeStageBaseline(gameTime);
        lastStageBaseline = baseline;
        playerSuspicion.entrySet().removeIf(entry -> entry.getValue().tick(gameTime, baseline));
        chunkSuspicion.entrySet().removeIf(entry -> entry.getValue().tick(gameTime, MIN_SUSPICION));
        structureSuspicion.entrySet().removeIf(entry -> entry.getValue().tick(gameTime, MIN_SUSPICION));
    }

    public double stageBaseline() {
        return lastStageBaseline;
    }

    public double adjustPlayer(UUID playerId, double delta, long gameTime, String reason) {
        SuspicionLedger ledger = playerSuspicion.computeIfAbsent(playerId, unused -> new SuspicionLedger());
        double tunedDelta = Herobrine.playerSettings().applyIntensity(playerId, delta);
        return ledger.adjust(tunedDelta, reason, gameTime);
    }

    public double setPlayer(UUID playerId, double value, long gameTime, String reason) {
        SuspicionLedger ledger = playerSuspicion.computeIfAbsent(playerId, unused -> new SuspicionLedger());
        return ledger.set(value, reason, gameTime);
    }

    public Optional<PlayerSuspicionDetail> playerDetails(UUID playerId) {
        SuspicionLedger ledger = playerSuspicion.get(playerId);
        if (ledger == null) {
            return Optional.empty();
        }
        return Optional.of(new PlayerSuspicionDetail(playerId, ledger.value(), ledger.history()));
    }

    /**
     * Lightweight getter used by manifestation scheduling to decide whether a player qualifies for a module.
     */
    public double getPlayerSuspicion(UUID playerId) {
        SuspicionLedger ledger = playerSuspicion.get(playerId);
        return ledger == null ? 0.0 : ledger.value();
    }

    public double adjustChunk(ServerWorld world, ChunkPos pos, double delta, long gameTime, String reason) {
        WorldAnchor anchor = WorldAnchor.of(world, pos);
        SuspicionLedger ledger = chunkSuspicion.computeIfAbsent(anchor, unused -> new SuspicionLedger());
        return ledger.adjust(delta, reason, gameTime);
    }

    public SuspicionSnapshot snapshot() {
        List<SuspicionSnapshot.PlayerSummary> playerSummaries = new ArrayList<>();
        Accumulator playerAccum = new Accumulator();
        playerSuspicion.forEach((uuid, ledger) -> {
            double value = ledger.value();
            if (value <= MIN_SUSPICION) {
                return;
            }
            playerSummaries.add(new SuspicionSnapshot.PlayerSummary(uuid, value));
            playerAccum.accept(value);
        });

        List<SuspicionSnapshot.PlayerSummary> hottestPlayers = playerSummaries.stream()
                .sorted(Comparator.comparingDouble(SuspicionSnapshot.PlayerSummary::suspicion).reversed())
                .limit(5)
                .toList();

        Accumulator chunkAccum = new Accumulator();
        chunkSuspicion.forEach((anchor, ledger) -> {
            double value = ledger.value();
            if (value <= MIN_SUSPICION) {
                return;
            }
            chunkAccum.accept(value);
        });

        return new SuspicionSnapshot(
                playerAccum.count(),
                playerAccum.average(),
                playerAccum.max(),
                chunkAccum.count(),
                chunkAccum.average(),
                chunkAccum.max(),
                hottestPlayers
        );
    }

    private double computeStageBaseline(long gameTime) {
        if (!Herobrine.isSummoned()) {
            return MIN_SUSPICION;
        }
        long summonTick = Herobrine.summonTick();
        if (summonTick < 0 || gameTime < summonTick) {
            return MIN_SUSPICION;
        }
        double days = Math.max(0.0, (gameTime - summonTick) / 24000.0);
        boolean destructive = Herobrine.configService().config().corruptionDestructive();
        double timeline = Math.max(4.0, Herobrine.configService().config().corruptionTimelineDays());
        double omenEnd = timeline * (3.0 / 14.0);
        double escalationEnd = timeline * (10.0 / 14.0);
        double corruptionEnd = timeline;
        if (days < omenEnd) {
            return lerp(18.0, 40.0, omenEnd <= 0 ? 1.0 : days / omenEnd);
        }
        if (days < escalationEnd) {
            double span = Math.max(0.001, escalationEnd - omenEnd);
            double end = destructive ? 70.0 : 65.0;
            return lerp(40.0, end, (days - omenEnd) / span);
        }
        if (!destructive) {
            return 70.0;
        }
        double span = Math.max(0.001, corruptionEnd - escalationEnd);
        double capped = Math.min(days, corruptionEnd);
        return lerp(70.0, 95.0, (capped - escalationEnd) / span);
    }

    private static double lerp(double start, double end, double progress) {
        double clamped = Math.max(0.0, Math.min(1.0, progress));
        return start + (end - start) * clamped;
    }

    private static final class SuspicionLedger {
        private double value = 0.0;
        private long lastGameTime = -1;
        private final ArrayDeque<SuspicionEvent> history = new ArrayDeque<>(HISTORY_LIMIT);

        synchronized double adjust(double delta, String reason, long gameTime) {
            double next = clamp(value + delta);
            double applied = next - value;
            value = next;
            recordHistory(applied, reason, gameTime);
            Herobrine.telemetry().recordSuspicion(applied);
            lastGameTime = gameTime;
            return value;
        }

        synchronized double set(double newValue, String reason, long gameTime) {
            double next = clamp(newValue);
            double delta = next - value;
            value = next;
            recordHistory(delta, reason, gameTime);
            Herobrine.telemetry().recordSuspicion(delta);
            lastGameTime = gameTime;
            return value;
        }

        synchronized boolean tick(long gameTime, double baseline) {
            if (lastGameTime >= 0 && gameTime > lastGameTime) {
                long elapsedTicks = gameTime - lastGameTime;
                double elapsedSeconds = elapsedTicks / 20.0;
                if (baseline > MIN_SUSPICION) {
                    double clampedBaseline = clamp(baseline);
                    if (value < clampedBaseline) {
                        double catchUp = elapsedSeconds * BASELINE_GROWTH_PER_SECOND;
                        if (catchUp > 0) {
                            value = Math.min(clampedBaseline, value + catchUp);
                        }
                    }
                } else if (value > MIN_SUSPICION) {
                    double decay = elapsedSeconds * DECAY_PER_SECOND;
                    if (decay > 0) {
                        value = Math.max(MIN_SUSPICION, value - decay);
                    }
                }
            }
            lastGameTime = Math.max(lastGameTime, gameTime);
            return baseline <= MIN_SUSPICION && value <= MIN_SUSPICION && history.isEmpty();
        }

        synchronized double value() {
            return value;
        }

        synchronized List<SuspicionEvent> history() {
            return List.copyOf(history);
        }

        private void recordHistory(double delta, String reason, long gameTime) {
            history.addFirst(new SuspicionEvent(gameTime, delta, value, reason));
            while (history.size() > HISTORY_LIMIT) {
                history.removeLast();
            }
            history.removeIf(event -> Math.abs(event.delta()) < 1.0e-3 && Math.abs(event.resultingValue()) < 1.0e-3);
        }

        private static double clamp(double value) {
            return Math.max(MIN_SUSPICION, Math.min(MAX_SUSPICION, value));
        }
    }

    private static final class Accumulator {
        private double total = 0.0;
        private double max = 0.0;
        private int count = 0;

        void accept(double value) {
            total += value;
            max = Math.max(max, value);
            count++;
        }

        int count() {
            return count;
        }

        double average() {
            return count == 0 ? 0.0 : total / count;
        }

        double max() {
            return max;
        }
    }
}
