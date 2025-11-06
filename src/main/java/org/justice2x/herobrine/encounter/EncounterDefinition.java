package org.justice2x.herobrine.encounter;

import com.google.gson.JsonObject;
import net.minecraft.util.Identifier;

/**
 * Data-driven definition describing when/how an encounter module should run.
 */
public record EncounterDefinition(
        Identifier id,
        EncounterPersona persona,
        double weight,
        int cooldownTicks,
        String title,
        String description
) {

    public static EncounterDefinition fromJson(Identifier id, JsonObject json) {
        EncounterPersona persona = EncounterPersona.fromString(
                json.has("persona") ? json.get("persona").getAsString() : EncounterPersona.WATCHER.name()
        );
        double weight = json.has("weight") ? json.get("weight").getAsDouble() : 1.0;
        int cooldown = json.has("cooldown_ticks") ? json.get("cooldown_ticks").getAsInt() : 20 * 60;
        String title = json.has("title") ? json.get("title").getAsString() : id.toString();
        String description = json.has("description") ? json.get("description").getAsString() : "No description";
        return new EncounterDefinition(id, persona, weight, cooldown, title, description);
    }
}
