package org.justice2x.herobrine.testing;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.EncounterContext;
import org.justice2x.herobrine.encounter.EncounterDirector;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Lightweight registry of QA scenarios invokable via `/echoes test <scenario>`.
 */
public final class TestScenarioRegistry {

    private static final Map<Identifier, Scenario> SCENARIOS = new LinkedHashMap<>();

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
            var context = new EncounterContext(
                    source.getServer(),
                    source.getPlayer(),
                    source,
                    source.getPlayer() != null ? director.resolvePersona(source.getPlayer().getUuid()) : EncounterDirector.DEFAULT_PERSONA,
                    source.getPlayer() != null && director.isSandbox(source.getPlayer().getUuid())
            );
            boolean fired = director.trigger(id("shrine_manifest"), context);
            source.sendFeedback(() -> msg(fired ? "Triggered shrine manifestation via test." : "Shrine manifestation not available."), false);
        });
    }

    public static void register(Identifier id, Scenario scenario) {
        SCENARIOS.put(id, scenario);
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

    private static net.minecraft.text.Text msg(String content) {
        return net.minecraft.text.Text.literal("[Echoes Test] " + content);
    }

    @FunctionalInterface
    public interface Scenario {
        void run(ServerCommandSource source) throws CommandSyntaxException;
    }
}
