package org.justice2x.herobrine.suspicion;

/**
 * Immutable log entry capturing how suspicion changed at a moment in time.
 *
 * @param gameTime       world time (ticks) when the change happened
 * @param delta          difference applied to the previous suspicion value
 * @param resultingValue suspicion after the delta was applied
 * @param reason         short human-readable description
 */
public record SuspicionEvent(long gameTime, double delta, double resultingValue, String reason) {
}
