package org.justice2x.herobrine.encounter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Data-driven definition describing when/how an encounter module should run.
 */
public record EncounterDefinition(
        Identifier id,
        EncounterPersona persona,
        double weight,
        int cooldownTicks,
        String title,
        String description,
        Set<EncounterPhase> phases,
        ManifestationTuning tuning,
        String commandAlias
) {

    public static EncounterDefinition fromJson(Identifier id, JsonObject json) {
        EncounterPersona persona = EncounterPersona.fromString(
                json.has("persona") ? json.get("persona").getAsString() : EncounterPersona.WATCHER.name()
        );
        double weight = json.has("weight") ? json.get("weight").getAsDouble() : 1.0;
        int cooldown = json.has("cooldown_ticks") ? json.get("cooldown_ticks").getAsInt() : 20 * 60;
        String title = json.has("title") ? json.get("title").getAsString() : id.toString();
        String description = json.has("description") ? json.get("description").getAsString() : "No description";
        Set<EncounterPhase> phases = parsePhases(json);
        ManifestationTuning tuning = parseTuning(json, persona);
        String alias = parseAlias(id, json);
        return new EncounterDefinition(id, persona, weight, cooldown, title, description, phases, tuning, alias);
    }

    public EncounterDefinition {
        phases = phases == null || phases.isEmpty()
                ? EnumSet.allOf(EncounterPhase.class)
                : EnumSet.copyOf(phases);
        commandAlias = sanitizeAlias(commandAlias == null ? deriveAlias(id) : commandAlias);
    }

    private static ManifestationTuning parseTuning(JsonObject json, EncounterPersona fallbackPersona) {
        double suspicionDelta = json.has("suspicion_delta") ? json.get("suspicion_delta").getAsDouble() : 5.0;
        double minSuspicion = json.has("min_suspicion") ? json.get("min_suspicion").getAsDouble() : 0.0;
        int duration = json.has("duration_ticks") ? json.get("duration_ticks").getAsInt() : 20 * 10;
        boolean sharedVision = !json.has("shared_vision") || json.get("shared_vision").getAsBoolean();

        Set<String> tags = new HashSet<>();
        if (json.has("tags") && json.get("tags").isJsonArray()) {
            json.getAsJsonArray("tags").forEach(element -> tags.add(element.getAsString().toLowerCase(Locale.ROOT)));
        }
        if (tags.isEmpty()) {
            tags.add(fallbackPersona.name().toLowerCase(Locale.ROOT));
        }

        Set<EncounterPersona> personaTags = new HashSet<>();
        if (json.has("persona_tags") && json.get("persona_tags").isJsonArray()) {
            JsonArray array = json.getAsJsonArray("persona_tags");
            array.forEach(element -> personaTags.add(EncounterPersona.fromString(element.getAsString())));
        }

        List<Identifier> audioCues = new ArrayList<>();
        if (json.has("audio_cues") && json.get("audio_cues").isJsonArray()) {
            JsonArray array = json.getAsJsonArray("audio_cues");
            array.forEach(element -> {
                Identifier parsed = Identifier.tryParse(element.getAsString());
                if (parsed != null) {
                    audioCues.add(parsed);
                }
            });
        }

        return new ManifestationTuning(suspicionDelta, minSuspicion, duration, sharedVision, tags, personaTags, audioCues);
    }

    public boolean supportsPersona(EncounterPersona persona) {
        return tuning.personaTags().isEmpty() || tuning.personaTags().contains(persona);
    }

    public boolean supportsPhase(EncounterPhase phase) {
        return phases.contains(phase);
    }

    public boolean meetsSuspicion(double suspicion) {
        return suspicion >= tuning.minSuspicion();
    }

    private static String parseAlias(Identifier id, JsonObject json) {
        if (!json.has("command")) {
            return deriveAlias(id);
        }
        String raw = json.get("command").getAsString();
        return sanitizeAlias(raw);
    }

    private static String deriveAlias(Identifier id) {
        String path = id.getPath();
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static String sanitizeAlias(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-./]", "");
        return normalized.isEmpty() ? null : normalized;
    }

    private static Set<EncounterPhase> parsePhases(JsonObject json) {
        Set<EncounterPhase> phases = EnumSet.noneOf(EncounterPhase.class);
        if (json.has("phases") && json.get("phases").isJsonArray()) {
            JsonArray array = json.getAsJsonArray("phases");
            array.forEach(element -> {
                EncounterPhase parsed = EncounterPhase.fromString(element.getAsString());
                if (parsed != null) {
                    phases.add(parsed);
                }
            });
        }
        return phases;
    }
}
