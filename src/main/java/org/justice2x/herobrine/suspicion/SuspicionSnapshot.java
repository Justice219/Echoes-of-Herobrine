package org.justice2x.herobrine.suspicion;

import java.util.List;
import java.util.UUID;

/**
 * Aggregated view of current suspicion data for commands, dashboards, and telemetry.
 */
public record SuspicionSnapshot(
        int trackedPlayers,
        double averagePlayerSuspicion,
        double maxPlayerSuspicion,
        int trackedChunks,
        double averageChunkSuspicion,
        double maxChunkSuspicion,
        List<PlayerSummary> hottestPlayers
) {

    public boolean isEmpty() {
        return trackedPlayers == 0 && trackedChunks == 0;
    }

    public record PlayerSummary(UUID playerId, double suspicion) {
    }
}
