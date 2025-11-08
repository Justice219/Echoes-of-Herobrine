package org.justice2x.herobrine.encounter;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.random.Random;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.suspicion.SuspicionSnapshot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Builds ambient pressure that automatically fires manifestations when Herobrine is ignored too long.
 */
public final class AggressionScheduler {

    private static final long CHECK_INTERVAL_TICKS = 80;
    private static final double BASE_ACCUMULATION = 0.04;
    private static final double AVG_WEIGHT = 0.0035;
    private static final double HOT_WEIGHT = 0.0012;
    private static final double DECAY_RATE = 0.05;
    private static final Set<String> VIOLENT_TAGS = Set.of(
            "hunter",
            "sabotage",
            "apparition",
            "aggressive",
            "violent",
            "leafless_tree",
            "omen_sign"
    );

    private final Random random = Random.create();
    private long lastCheckTick = 0L;
    private long lastManifestTick = -1L;
    private double pressure = 0.0;
    private double lastThreshold = 0.5;
    private long currentDay = -1L;
    private int eventsToday = 0;
    private int dayLimit = 0;

    public void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (!Herobrine.isSummoned() || server.getPlayerManager().getPlayerList().isEmpty()) {
            soften();
            return;
        }
        ServerWorld overworld = server.getOverworld();
        long time = overworld.getTime();
        if (!canFireToday(time, overworld)) {
            soften();
            return;
        }
        if (time - lastCheckTick < CHECK_INTERVAL_TICKS) {
            return;
        }
        lastCheckTick = time;

        SuspicionSnapshot snapshot = Herobrine.suspicionTracker().snapshot();
        accumulatePressure(overworld, time, snapshot);
        if (Herobrine.encounterDirector().isPaused()) {
            return;
        }
        double threshold = computeThreshold(time);
        if (pressure < threshold) {
            return;
        }
        boolean fired = pushManifestation(server, snapshot, overworld);
        if (fired) {
            lastManifestTick = time;
            eventsToday++;
            pressure *= 0.35;
        } else {
            pressure = Math.min(1.0, pressure + 0.08);
        }
    }

    private void soften() {
        pressure = Math.max(0.0, pressure - DECAY_RATE);
    }

    private void accumulatePressure(ServerWorld world, long gameTime, SuspicionSnapshot snapshot) {
        double avg = snapshot.averagePlayerSuspicion();
        double hottest = snapshot.maxPlayerSuspicion();
        double idleTicks = lastManifestTick < 0 ? gameTime : Math.max(0, gameTime - lastManifestTick);
        double idleBoost = Math.min(0.35, idleTicks / 6000.0);
        double nightBoost = isNight(world.getTimeOfDay()) ? 0.08 : 0.0;
        pressure = Math.min(1.0, pressure + BASE_ACCUMULATION + avg * AVG_WEIGHT + hottest * HOT_WEIGHT + idleBoost + nightBoost);
    }

    private double computeThreshold(long time) {
        double idleTicks = lastManifestTick < 0 ? time : Math.max(0, time - lastManifestTick);
        double idleFactor = Math.min(0.3, idleTicks / 12000.0);
        double base = Math.max(0.25, 0.65 - idleFactor);
        boolean night = isNight(time);
        double threshold = night ? Math.max(0.15, base - 0.1) : base;
        lastThreshold = threshold;
        return threshold;
    }

    private boolean pushManifestation(MinecraftServer server, SuspicionSnapshot snapshot, ServerWorld overworld) {
        ServerPlayerEntity target = pickTarget(server, snapshot);
        if (target == null) {
            Herobrine.debugHud().announce(server, Text.literal("[Echoes] Aggression idle: no eligible player.").formatted(Formatting.DARK_PURPLE));
            return false;
        }
        EncounterDirector director = Herobrine.encounterDirector();
        double suspicion = Herobrine.suspicionTracker().getPlayerSuspicion(target.getUuid());
        AggressionTier tier = AggressionTier.from(pressure, suspicion);
        EncounterPersona persona = director.resolvePersona(target.getUuid());
        Collection<EncounterDefinition> definitions = director.definitionsView();
        CorruptionStage stage = Herobrine.corruptionStage(overworld);
        List<EncounterDefinition> pool = buildPool(
                definitions,
                director.phase(),
                persona,
                suspicion + tier.suspicionBonus(),
                tier,
                stage == CorruptionStage.OMEN
        );
        if (pool.isEmpty()) {
            Herobrine.debugHud().announce(server, Text.literal("[Echoes] Aggression idle: no encounter matches current tier.").formatted(Formatting.GRAY));
            return false;
        }
        EncounterDefinition choice = pool.get(random.nextInt(pool.size()));
        EncounterContext context = new EncounterContext(
                server,
                target,
                target.getCommandSource(),
                persona,
                director.isSandbox(target.getUuid()),
                true
        );
        boolean fired = director.trigger(choice.id(), context);
        if (fired) {
            Herobrine.debugHud().announce(server,
                    Text.literal(String.format("[Echoes] Aggression fired %s at %s (pressure %.2f ≥ %.2f).",
                            choice.id().getPath(),
                            target.getName().getString(),
                            pressure,
                            lastThreshold))
                            .formatted(Formatting.RED));
        } else {
            Herobrine.debugHud().announce(server,
                    Text.literal("[Echoes] Aggression attempt failed to start module " + choice.id()).formatted(Formatting.GRAY));
        }
        return fired;
    }

    private boolean canFireToday(long time, ServerWorld world) {
        long day = time / 24000L;
        if (day != currentDay) {
            currentDay = day;
            eventsToday = 0;
            dayLimit = computeDailyLimit(world);
        }
        return eventsToday < dayLimit;
    }

    private int computeDailyLimit(ServerWorld world) {
        if (!Herobrine.isSummoned()) {
            return 0;
        }
        long days = Herobrine.daysSinceSummon(world);
        if (days < 0) {
            return 0;
        }
        CorruptionStage stage = Herobrine.corruptionStage(world);
        int progressive = (int) Math.min(5, Math.max(1, days + 1));
        int base = switch (stage) {
            case DORMANT -> 0;
            case OMEN -> Math.min(progressive, 2);
            case ESCALATION -> Math.max(2, progressive);
            case CORRUPTION -> 5;
        };
        int limit = isNight(world.getTimeOfDay()) ? base + 1 : base;
        if (stage == CorruptionStage.OMEN) {
            limit = Math.max(limit, 2);
            limit = Math.min(limit, 3);
        }
        return limit;
    }

    public double pressure() {
        return pressure;
    }

    public int eventsToday() {
        return eventsToday;
    }

    public int dayLimit() {
        return dayLimit;
    }

    public double currentThreshold() {
        return lastThreshold;
    }

    public long ticksUntilNextCheck(long time) {
        long elapsed = time - lastCheckTick;
        return Math.max(0, CHECK_INTERVAL_TICKS - Math.max(0, elapsed));
    }

    private ServerPlayerEntity pickTarget(MinecraftServer server, SuspicionSnapshot snapshot) {
        if (snapshot != null && snapshot.hottestPlayers() != null && !snapshot.hottestPlayers().isEmpty()) {
            List<SuspicionSnapshot.PlayerSummary> ordered = snapshot.hottestPlayers().stream()
                    .sorted(Comparator.comparingDouble(SuspicionSnapshot.PlayerSummary::suspicion).reversed())
                    .collect(Collectors.toList());
            for (SuspicionSnapshot.PlayerSummary summary : ordered) {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(summary.playerId());
                if (player != null && !player.isSpectator()) {
                    return player;
                }
            }
        }
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList().stream()
                .filter(player -> !player.isSpectator())
                .collect(Collectors.toList());
        if (players.isEmpty()) {
            return null;
        }
        return players.get(random.nextInt(players.size()));
    }

    private List<EncounterDefinition> buildPool(Collection<EncounterDefinition> definitions,
                                                EncounterPhase phase,
                                                EncounterPersona persona,
                                                double effectiveSuspicion,
                                                AggressionTier tier,
                                                boolean omenStage) {
        List<EncounterDefinition> violent = new ArrayList<>();
        List<EncounterDefinition> calm = new ArrayList<>();
        for (EncounterDefinition definition : definitions) {
            if (!definition.supportsPhase(phase)) {
                continue;
            }
            if (!definition.supportsPersona(persona)) {
                continue;
            }
            if (effectiveSuspicion < definition.tuning().minSuspicion()) {
                continue;
            }
            if (omenStage && isAggressive(definition)) {
                continue;
            }
            if (isAggressive(definition)) {
                violent.add(definition);
            } else {
                calm.add(definition);
            }
        }
        if (tier.requireViolent()) {
            return violent.isEmpty() ? calm : violent;
        }
        if (tier.preferViolent() && !violent.isEmpty()) {
            return violent;
        }
        if (violent.isEmpty() && calm.isEmpty()) {
            return List.of();
        }
        List<EncounterDefinition> pool = new ArrayList<>(violent);
        pool.addAll(calm);
        return pool;
    }

    private static boolean isNight(long worldTime) {
        long dayTime = worldTime % 24000L;
        return dayTime >= 13000 && dayTime <= 23000;
    }

    private boolean isAggressive(EncounterDefinition definition) {
        return definition.persona() == EncounterPersona.HUNTER
                || definition.tuning().suspicionDelta() >= 8.0
                || definition.tuning().tags().stream().anyMatch(VIOLENT_TAGS::contains);
    }

    private enum AggressionTier {
        BROODING(0.0, false, false),
        STALKING(4.0, true, false),
        RELENTLESS(12.0, true, true);

        private final double suspicionBonus;
        private final boolean preferViolent;
        private final boolean requireViolent;

        AggressionTier(double suspicionBonus, boolean preferViolent, boolean requireViolent) {
            this.suspicionBonus = suspicionBonus;
            this.preferViolent = preferViolent;
            this.requireViolent = requireViolent;
        }

        double suspicionBonus() {
            return suspicionBonus;
        }

        boolean preferViolent() {
            return preferViolent;
        }

        boolean requireViolent() {
            return requireViolent;
        }

        static AggressionTier from(double pressure, double suspicion) {
            double score = pressure + (suspicion / 120.0);
            if (score >= 1.2) {
                return RELENTLESS;
            }
            if (score >= 0.65) {
                return STALKING;
            }
            return BROODING;
        }
    }
}
