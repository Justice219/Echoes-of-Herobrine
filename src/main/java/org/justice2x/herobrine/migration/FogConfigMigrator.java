package org.justice2x.herobrine.migration;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.justice2x.herobrine.encounter.EncounterPersona;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads legacy *From the Fog* configuration files and produces a normalized {@link FogProfile}.
 */
public final class FogConfigMigrator {

    private static final Gson GSON = new Gson();
    private static final String LEGACY_FOLDER = "fromthefog";

    public MigrationResult migrate() {
        Path configDir = FabricLoader.getInstance().getConfigDir().resolve(LEGACY_FOLDER);
        if (Files.notExists(configDir)) {
            return MigrationResult.failure("No fromthefog config directory found under " + configDir, List.of());
        }

        List<String> warnings = new ArrayList<>();
        Optional<JsonObject> jsonConfig = readJson(configDir.resolve("config.json"), warnings);
        if (jsonConfig.isEmpty()) {
            warnings.add("config.json missing or unreadable; using defaults.");
        }

        double suspicionMultiplier = 1.0;
        Map<EncounterPersona, Double> personaWeights = new EnumMap<>(EncounterPersona.class);

        if (jsonConfig.isPresent()) {
            JsonObject root = jsonConfig.get();
            if (root.has("suspicion_multiplier")) {
                suspicionMultiplier = root.get("suspicion_multiplier").getAsDouble();
            }
            if (root.has("persona_weights") && root.get("persona_weights").isJsonObject()) {
                root.get("persona_weights").getAsJsonObject().entrySet().forEach(entry -> {
                    try {
                        EncounterPersona persona = EncounterPersona.fromString(entry.getKey());
                        personaWeights.put(persona, entry.getValue().getAsDouble());
                    } catch (IllegalArgumentException ex) {
                        warnings.add("Unknown persona key '" + entry.getKey() + "' in legacy config.");
                    }
                });
            }
        }

        FogProfile profile = new FogProfile(suspicionMultiplier, personaWeights);
        String message = "Imported legacy config from " + configDir;
        return MigrationResult.success(message, profile, warnings);
    }

    private Optional<JsonObject> readJson(Path path, List<String> warnings) {
        if (Files.notExists(path)) {
            return Optional.empty();
        }
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return Optional.of(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (IOException | IllegalStateException ex) {
            warnings.add("Failed to parse " + path.getFileName() + ": " + ex.getMessage());
            return Optional.empty();
        }
    }
}
