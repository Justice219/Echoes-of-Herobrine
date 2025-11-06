package org.justice2x.herobrine.suspicion;

import java.util.List;
import java.util.UUID;

/**
 * Snapshot of a single player's suspicion including recent history for command introspection/tests.
 *
 * @param playerId     UUID of the tracked player
 * @param suspicion    current suspicion value (0-100)
 * @param recentEvents latest events ordered newest-first
 */
public record PlayerSuspicionDetail(UUID playerId, double suspicion, List<SuspicionEvent> recentEvents) {
}
