package org.justice2x.herobrine.structure;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.suspicion.SuspicionTracker;
import org.justice2x.herobrine.util.BlockTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Lightweight structure spawner that seeds Echo markers based on suspicion tiers.
 */
public final class EchoStructureManager {

    private final Map<Identifier, EchoStructureDefinition> definitions = new HashMap<>();
    private final Map<Identifier, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> playerAttempts = new HashMap<>();
    private final Random random = new Random();

    public void reload(Map<Identifier, EchoStructureDefinition> defs) {
        definitions.clear();
        definitions.putAll(defs);
        cooldowns.keySet().retainAll(defs.keySet());
        Herobrine.LOGGER.info("[Echoes] Loaded {} echo structure template(s).", defs.size());
    }

    public void tick(MinecraftServer server) {
        if (definitions.isEmpty()) {
            return;
        }
        long time = server.getOverworld().getTime();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (time - playerAttempts.getOrDefault(player.getUuid(), 0L) < 400) {
                continue;
            }
            playerAttempts.put(player.getUuid(), time);
            attemptPlacement(player, time);
        }
    }

    private void attemptPlacement(ServerPlayerEntity player, long time) {
        ServerWorld world = player.getCommandSource().getWorld();
        double suspicion = Herobrine.suspicionTracker().getPlayerSuspicion(player.getUuid());
        definitions.values().stream()
                .filter(def -> def.supports(world, player.getBlockPos(), suspicion))
                .filter(def -> isOffCooldown(def, time))
                .filter(def -> random.nextDouble() <= def.weight())
                .findFirst()
                .ifPresent(def -> placeStructure(def, world, player.getBlockPos(), time, suspicion));
    }

    private boolean isOffCooldown(EchoStructureDefinition definition, long time) {
        return cooldowns.getOrDefault(definition.id(), Long.MIN_VALUE) + definition.cooldownTicks() <= time;
    }

    private void placeStructure(EchoStructureDefinition definition, ServerWorld world, BlockPos near, long time, double suspicion) {
        Optional<BlockPos> origin = findPlacement(definition, world, near);
        if (origin.isEmpty()) {
            return;
        }
        BlockTemplate template = definition.template();
        BlockPos pos = origin.get();
        template.place(world, pos);
        cooldowns.put(definition.id(), time);
        SuspicionTracker tracker = Herobrine.suspicionTracker();
        tracker.adjustChunk(world, new ChunkPos(pos), Math.max(1.0, definition.minSuspicion() / 2.0), time, "structure:" + definition.id());
    }

    private Optional<BlockPos> findPlacement(EchoStructureDefinition definition, ServerWorld world, BlockPos near) {
        for (int attempt = 0; attempt < 8; attempt++) {
            int dx = random.nextInt(definition.range() * 2 + 1) - definition.range();
            int dz = random.nextInt(definition.range() * 2 + 1) - definition.range();
            BlockPos surface = definition.findSurface(world, near.add(dx, 0, dz));
            BlockPos candidate = surface.up();
            if (definition.template().canPlace(world, candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
}
