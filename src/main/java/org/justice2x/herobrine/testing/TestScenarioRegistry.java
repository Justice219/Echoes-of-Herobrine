package org.justice2x.herobrine.testing;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.EncounterContext;
import org.justice2x.herobrine.encounter.EncounterDirector;
import org.justice2x.herobrine.encounter.EncounterDefinition;
import org.justice2x.herobrine.encounter.EncounterPhase;
import org.justice2x.herobrine.encounter.EncounterPersona;
import org.justice2x.herobrine.encounter.ManifestationTuning;
import org.justice2x.herobrine.encounter.ManifestationReplicator;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lightweight registry of QA scenarios invokable via `/echoes test <scenario>`.
 */
public final class TestScenarioRegistry {

    private static final Map<Identifier, Scenario> SCENARIOS = new LinkedHashMap<>();
    private static final Set<Identifier> AUTO_SCENARIOS = new HashSet<>();

    private TestScenarioRegistry() {
    }

    public static void bootstrap() {
        register(id("shrine_ping"), source -> {
            var world = source.getWorld();
            long time = world.getTime();
            if (source.getPlayer() != null) {
                Herobrine.suspicionTracker().adjustPlayer(source.getPlayer().getUuid(), 5, time, "scenario:shrine_ping");
            }
            source.sendFeedback(() -> msg("Raised suspicion via shrine test."), false);
        });

        register(id("encounter_ping"), source -> {
            EncounterDirector director = Herobrine.encounterDirector();
            EncounterContext context = contextFor(source);
            boolean fired = director.trigger(id("shrine_manifest"), context);
            source.sendFeedback(() -> msg(fired ? "Triggered shrine manifestation via test." : "Shrine manifestation not available."), false);
        });

        register(id("apparition_demo"), source -> {
            if (source.getPlayer() == null) {
                source.sendError(net.minecraft.text.Text.literal("Player context required for apparition_demo"));
                return;
            }
            var player = source.getPlayer();
            var director = Herobrine.encounterDirector();
            Identifier module = Identifier.of(Herobrine.MOD_ID, "echoes/encounters/apparition_candle_flicker");
            EncounterContext context = contextFor(source);
            Herobrine.suspicionTracker().adjustPlayer(player.getUuid(), 12, source.getWorld().getTime(), "scenario:apparition_demo");
            boolean fired = director.trigger(module, context);
            source.sendFeedback(() -> msg(fired ? "Spawned apparition demo." : "Apparition module rejected trigger."), false);
        });

        register(id("sabotage_demo"), source -> {
            ServerCommandSource commandSource = source;
            Identifier module = Identifier.of(Herobrine.MOD_ID, "echoes/encounters/apparition_redstone_bleed");
            EncounterDirector director = Herobrine.encounterDirector();
            EncounterContext context = contextFor(commandSource);
            boolean fired = director.trigger(module, context);
            source.sendFeedback(() -> msg(fired ? "Triggered sabotage/bleed module." : "Module not ready."), false);
        });

        register(id("cross_dimension_broadcast"), source -> {
            var server = source.getServer();
            if (server.getPlayerManager().getPlayerList().isEmpty()) {
                source.sendError(net.minecraft.text.Text.literal("[Echoes] No players online for broadcast test."));
                return;
            }
            ManifestationTuning tuning = ManifestationTuning.defaultTuning();
            EncounterDefinition definition = new EncounterDefinition(
                    Identifier.of(Herobrine.MOD_ID, "tests/cross_dimension_broadcast"),
                    EncounterPersona.WATCHER,
                    1.0,
                    20,
                    "Cross-Dimension Pulse",
                    "Synthetic broadcast validating Nether/End listeners.",
                    EnumSet.allOf(EncounterPhase.class),
                    tuning,
                    "cross_dim_pulse"
            );
            EncounterContext context = contextFor(source);
            ManifestationReplicator.broadcast(definition, context);
            Map<String, Long> distribution = server.getPlayerManager().getPlayerList().stream()
                    .collect(java.util.stream.Collectors.groupingBy(
                            player -> player.getCommandSource().getWorld().getRegistryKey().getValue().toString(),
                            java.util.stream.Collectors.counting()
                    ));
            source.sendFeedback(() -> msg("Broadcast sent. Dimension coverage: " + distribution), false);
        });
    }

    public static void register(Identifier id, Scenario scenario) {
        SCENARIOS.put(id, scenario);
    }

    public static synchronized void syncEncounterScenarios(Set<Identifier> moduleIds) {
        AUTO_SCENARIOS.forEach(SCENARIOS::remove);
        AUTO_SCENARIOS.clear();
        moduleIds.forEach(moduleId -> {
            Identifier scenarioId = autoScenarioId(moduleId);
            SCENARIOS.put(scenarioId, source -> {
                EncounterDirector director = Herobrine.encounterDirector();
                EncounterContext context = contextFor(source);
                boolean fired = director.trigger(moduleId, context);
                source.sendFeedback(() -> msg(fired
                        ? "Triggered " + moduleId + " via auto scenario."
                        : "Module " + moduleId + " rejected trigger."), false);
            });
            AUTO_SCENARIOS.add(scenarioId);
        });
    }

    public static Optional<Scenario> get(Identifier id) {
        return Optional.ofNullable(SCENARIOS.get(id));
    }

    public static Map<Identifier, Scenario> all() {
        return Collections.unmodifiableMap(SCENARIOS);
    }

    private static Identifier id(String path) {
        return Identifier.of(Herobrine.MOD_ID, path);
    }

    private static Identifier autoScenarioId(Identifier moduleId) {
        String sanitized = moduleId.getNamespace() + "_" + moduleId.getPath().replace('/', '_');
        return Identifier.of(Herobrine.MOD_ID, "auto/" + sanitized);
    }

    private static EncounterContext contextFor(ServerCommandSource source) {
        EncounterDirector director = Herobrine.encounterDirector();
        boolean hasPlayer = source.getPlayer() != null;
        EncounterPersona persona = hasPlayer ? director.resolvePersona(source.getPlayer().getUuid()) : EncounterDirector.DEFAULT_PERSONA;
        boolean sandbox = hasPlayer && director.isSandbox(source.getPlayer().getUuid());
        return new EncounterContext(source.getServer(), source.getPlayer(), source, persona, sandbox);
    }

    private static net.minecraft.text.Text msg(String content) {
        return net.minecraft.text.Text.literal("[Echoes Test] " + content);
    }

    @FunctionalInterface
    public interface Scenario {
        void run(ServerCommandSource source) throws CommandSyntaxException;
    }
}
