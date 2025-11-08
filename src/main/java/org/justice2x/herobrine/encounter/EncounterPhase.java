package org.justice2x.herobrine.encounter;

import java.util.Locale;

/**
 * Global director phases derived from the PRD's four-stage arc (seeding → escalation → revelation → pursuit).
 */
public enum EncounterPhase {
    SEEDING("Seeding", "Quiet legends and low-intensity sightings"),
    ESCALATION("Escalation", "Aggressive sabotage and pressure buildup"),
    REVELATION("Revelation", "Persistent hauntings and shrine assaults"),
    PURSUIT("Pursuit", "Full hunts and world corruption events");

    private final String displayName;
    private final String description;

    EncounterPhase(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static EncounterPhase fromString(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (EncounterPhase phase : values()) {
            if (phase.name().equals(normalized)) {
                return phase;
            }
        }
        return null;
    }
}
