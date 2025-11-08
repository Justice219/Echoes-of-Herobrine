package org.justice2x.herobrine.encounter;

/**
 * Describes broad phases of the summoning timeline.
 */
public enum CorruptionStage {
    DORMANT("Dormant"),
    OMEN("First Omens"),
    ESCALATION("Escalation"),
    CORRUPTION("Corruption");

    private final String displayName;

    CorruptionStage(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public boolean atLeast(CorruptionStage other) {
        return this.ordinal() >= other.ordinal();
    }

    public static CorruptionStage fromDays(long daysSinceSummon, boolean destructiveEnabled, double timelineDays) {
        if (daysSinceSummon < 0) {
            return DORMANT;
        }
        double timeline = Math.max(4.0, timelineDays);
        double omenEnd = timeline * (3.0 / 14.0);
        double escalationEnd = timeline * (10.0 / 14.0);
        if (daysSinceSummon < omenEnd) {
            return OMEN;
        }
        if (daysSinceSummon < escalationEnd) {
            return ESCALATION;
        }
        return destructiveEnabled ? CORRUPTION : ESCALATION;
    }
}
