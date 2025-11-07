package org.justice2x.herobrine.compat.claim;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

/**
 * Adapter interface for claim mods so Echoes can avoid griefing protected regions.
 */
public interface ClaimIntegration {

    /**
     * @return unique adapter id (usually the mod id).
     */
    String id();

    /**
     * @param actor player UUID when the change is player-driven, {@code null} for system-level events.
     * @return {@code true} when the claim mod forbids Echoes from modifying the target position.
     */
    boolean isProtected(ServerWorld world, BlockPos pos, UUID actor);
}
