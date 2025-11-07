package org.justice2x.herobrine.encounter;

import java.util.Locale;

/**
 * Global director phases derived from the PRD's four-stage arc (seeding → escalation → revelation → pursuit).
 */
public enum EncounterPhase {
    SEEDING("Seeding"),
    ESCALATION("Escalation"),
    REVELATION("Revelation"),
    PURSUIT("Pursuit");

    private final String displayName;

    EncounterPhase(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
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
