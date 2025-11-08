package org.justice2x.herobrine.encounter;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.entity.WhiteEyesAnimalHelper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Periodically spawns possessed livestock during high corruption nights.
 */
public final class PossessedAnimalSpawner {

    private final Map<UUID, Long> lastSpawn = new HashMap<>();
    private static final long INTERVAL_TICKS = 800L;

    public void tick(MinecraftServer server) {
        if (server == null || !Herobrine.isSummoned()) {
            return;
        }
        ServerWorld world = server.getOverworld();
        CorruptionStage stage = Herobrine.corruptionStage(world);
        if (!stage.atLeast(CorruptionStage.ESCALATION)) {
            return;
        }
        long time = world.getTime();
        long dayTime = world.getTimeOfDay() % 24000L;
        boolean night = dayTime >= 13000 && dayTime <= 23000;
        if (!night) {
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.isSpectator()) {
                continue;
            }
            long last = lastSpawn.getOrDefault(player.getUuid(), Long.MIN_VALUE);
            if (time - last < INTERVAL_TICKS) {
                continue;
            }
            double suspicion = Herobrine.suspicionTracker().getPlayerSuspicion(player.getUuid());
            if (stage == CorruptionStage.ESCALATION && suspicion < 25.0) {
                continue;
            }
            int count = stage == CorruptionStage.CORRUPTION ? 3 : 2;
            BlockPos anchor = player.getBlockPos().add(world.random.nextBetween(-6, 6), 0, world.random.nextBetween(-6, 6));
            WhiteEyesAnimalHelper.spawn(world, anchor, count);
            lastSpawn.put(player.getUuid(), time);
            player.sendMessage(
                    Text.literal("[Echoes] Livestock glare with white eyes nearby.").formatted(Formatting.DARK_RED),
                    false);
        }
    }
}
