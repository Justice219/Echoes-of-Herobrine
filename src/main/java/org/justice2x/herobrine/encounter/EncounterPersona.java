package org.justice2x.herobrine.encounter;

import net.minecraft.util.Identifier;

/**
 * Represents major AI personas that influence encounter tone and behavior.
 */
public enum EncounterPersona {
    WATCHER,
    TRICKSTER,
    HUNTER,
    OMEN;

    public static EncounterPersona fromString(String raw) {
        for (EncounterPersona persona : values()) {
            if (persona.name().equalsIgnoreCase(raw)) {
                return persona;
            }
        }
        throw new IllegalArgumentException("Unknown persona: " + raw);
    }
}
