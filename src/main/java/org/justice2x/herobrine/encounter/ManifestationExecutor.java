package org.justice2x.herobrine.encounter;

import net.minecraft.server.network.ServerPlayerEntity;
import org.justice2x.herobrine.Herobrine;

import java.util.List;

/**
 * Applies manifestation effects server-side (suspicion deltas, shared legends broadcasts).
 */
public final class ManifestationExecutor {

    private ManifestationExecutor() {
    }

    public static void run(EncounterDefinition definition, EncounterContext context) {
        if (context.server() == null) {
            return;
        }
        applySuspicion(definition, context);
        ManifestationReplicator.broadcast(definition, context);
        EnvironmentalManifestations.apply(definition, context);
        ApparitionSummoner.spawn(definition, context);
    }

    private static void applySuspicion(EncounterDefinition definition, EncounterContext context) {
        double delta = definition.tuning().suspicionDelta();
        if (Math.abs(delta) < 1.0e-4) {
            return;
        }
        long time = context.server().getOverworld().getTime();
        if (context.hasPlayer()) {
            Herobrine.suspicionTracker().adjustPlayer(context.player().getUuid(), delta, time, reason(definition));
            return;
        }
        List<ServerPlayerEntity> players = context.server().getPlayerManager().getPlayerList();
        if (players.isEmpty()) {
            return;
        }
        double split = delta / players.size();
        players.forEach(player -> Herobrine.suspicionTracker().adjustPlayer(player.getUuid(), split, time, reason(definition)));
    }

    private static String reason(EncounterDefinition definition) {
        return "manifestation:" + definition.id();
    }
}
