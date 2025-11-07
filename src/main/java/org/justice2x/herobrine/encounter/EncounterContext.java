package org.justice2x.herobrine.encounter;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Provides contextual data about who/what triggered an encounter module.
 */
public record EncounterContext(
        MinecraftServer server,
        ServerPlayerEntity player,
        ServerCommandSource source,
        EncounterPersona persona,
        boolean sandboxMode,
        boolean silent
) {

    public EncounterContext(MinecraftServer server,
                            ServerPlayerEntity player,
                            ServerCommandSource source,
                            EncounterPersona persona,
                            boolean sandboxMode) {
        this(server, player, source, persona, sandboxMode, false);
    }

    public boolean hasPlayer() {
        return player != null;
    }
}
