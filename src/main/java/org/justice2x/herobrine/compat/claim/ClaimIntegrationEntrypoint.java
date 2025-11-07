package org.justice2x.herobrine.compat.claim;

/**
 * Fabric entrypoint that external mods (Lands, WorldGuard, etc.) can implement to register claim adapters.
 */
@FunctionalInterface
public interface ClaimIntegrationEntrypoint {
    ClaimIntegration create();
}
