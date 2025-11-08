package org.justice2x.herobrine.structure;

import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.CorruptionStage;
import org.justice2x.herobrine.entity.WhiteEyesAnimalHelper;
import org.justice2x.herobrine.suspicion.SuspicionTracker;
import org.justice2x.herobrine.util.BlockTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Lightweight structure spawner that seeds Echo markers based on suspicion tiers.
 */
public final class EchoStructureManager {

    private final Map<Identifier, EchoStructureDefinition> definitions = new HashMap<>();
    private final Map<Identifier, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> playerAttempts = new HashMap<>();
    private final Map<Identifier, ArrayDeque<StructureMarker>> markers = new HashMap<>();
    private final Random random = new Random();
    private static final int MAX_MARKERS = 32;
    private static final int MAX_ATTEMPTS_PER_PLAYER = 3;
    private static final double MIN_PLACEMENT_CHANCE = 0.35;
    private static final double MAX_PLACEMENT_CHANCE = 0.95;
    private static final double WEIGHT_BOOST = 1.75;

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
        List<EchoStructureDefinition> candidates = definitions.values().stream()
                .filter(def -> def.supports(world, player.getBlockPos(), suspicion))
                .filter(def -> isOffCooldown(def, time))
                .collect(Collectors.toCollection(ArrayList::new));
        if (candidates.isEmpty()) {
            return;
        }
        Collections.shuffle(candidates, random);
        int attempts = Math.min(MAX_ATTEMPTS_PER_PLAYER, candidates.size());
        for (int i = 0; i < attempts; i++) {
            EchoStructureDefinition def = candidates.get(i);
            double chance = Math.min(MAX_PLACEMENT_CHANCE, Math.max(MIN_PLACEMENT_CHANCE, def.weight() * WEIGHT_BOOST));
            if (random.nextDouble() > chance) {
                continue;
            }
            if (placeStructure(def, world, player.getBlockPos(), time, suspicion)) {
                break;
            }
        }
    }

    private boolean isOffCooldown(EchoStructureDefinition definition, long time) {
        return cooldowns.getOrDefault(definition.id(), Long.MIN_VALUE) + definition.cooldownTicks() <= time;
    }

    private boolean placeStructure(EchoStructureDefinition definition, ServerWorld world, BlockPos near, long time, double suspicion) {
        Optional<BlockPos> origin = findPlacement(definition, world, near);
        if (origin.isEmpty()) {
            return false;
        }
        BlockTemplate template = definition.template();
        BlockPos pos = origin.get();
        template.place(world, pos);
        cooldowns.put(definition.id(), time);
        registerMarker(definition.id(), world, pos, time);
        Herobrine.LOGGER.info("[Echoes] Placed structure '{}' at {} in {} (suspicion {}).",
                definition.id(), pos, world.getRegistryKey().getValue(), String.format(Locale.US, "%.2f", suspicion));
        applyEffects(definition, world, pos, suspicion);
        SuspicionTracker tracker = Herobrine.suspicionTracker();
        tracker.adjustChunk(world, new ChunkPos(pos), Math.max(1.0, definition.minSuspicion() / 2.0), time, "structure:" + definition.id());
        return true;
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

    public Optional<StructureMarker> locateNearest(Identifier id, ServerWorld world, BlockPos origin) {
        var queue = markers.get(id);
        if (queue == null || queue.isEmpty()) {
            return Optional.empty();
        }
        RegistryKey<World> key = world.getRegistryKey();
        StructureMarker best = null;
        double bestDist = Double.MAX_VALUE;
        List<StructureMarker> stale = new ArrayList<>();
        for (StructureMarker marker : queue) {
            if (!marker.world().equals(key)) {
                continue;
            }
            double dist = marker.pos().getSquaredDistance(origin);
            if (dist < bestDist) {
                bestDist = dist;
                best = marker;
            }
            if (world.getTime() - marker.createdTick() > 24000L * 7) {
                stale.add(marker);
            }
        }
        queue.removeAll(stale);
        return Optional.ofNullable(best);
    }

    public List<Identifier> definitionIds() {
        return new ArrayList<>(definitions.keySet());
    }

    private void registerMarker(Identifier id, ServerWorld world, BlockPos pos, long time) {
        ArrayDeque<StructureMarker> queue = markers.computeIfAbsent(id, unused -> new ArrayDeque<>());
        queue.addLast(new StructureMarker(id, world.getRegistryKey(), pos.toImmutable(), time));
        while (queue.size() > MAX_MARKERS) {
            queue.removeFirst();
        }
    }

    private void applyEffects(EchoStructureDefinition definition, ServerWorld world, BlockPos center, double suspicion) {
        if (definition.effects().isEmpty()) {
            return;
        }
        int radius = Math.max(4, definition.effectRadius());
        for (String effect : definition.effects()) {
            switch (effect) {
                case "deforest" -> clearTrees(world, center, radius);
                case "vacate_village" -> emptyVillage(world, center, radius);
                case "spawn_white_animals" -> spawnWhiteEyes(world, center, radius);
                default -> {}
            }
        }
    }

    private void clearTrees(ServerWorld world, BlockPos center, int radius) {
        for (BlockPos pos : BlockPos.iterate(center.add(-radius, -2, -radius), center.add(radius, 6, radius))) {
            BlockState state = world.getBlockState(pos);
            if (state.isIn(net.minecraft.registry.tag.BlockTags.LOGS) || state.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
        for (BlockPos pos : BlockPos.iterate(center.add(-radius, -1, -radius), center.add(radius, 1, radius))) {
            BlockPos below = pos.down();
            BlockState state = world.getBlockState(below);
            if (state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.DIRT)) {
                world.setBlockState(below, Blocks.COARSE_DIRT.getDefaultState(), Block.NOTIFY_ALL);
            }
        }
    }

    private void emptyVillage(ServerWorld world, BlockPos center, int radius) {
        Box box = Box.of(center.toCenterPos(), radius * 2.0, 8.0, radius * 2.0);
        world.getEntitiesByClass(VillagerEntity.class, box, villager -> true)
                .forEach(villager -> {
                    world.spawnParticles(ParticleTypes.ASH, villager.getX(), villager.getBodyY(0.5), villager.getZ(), 4, 0.05, 0.05, 0.05, 0.01);
                    villager.discard();
                });
        world.getEntitiesByClass(AnimalEntity.class, box, animal -> true)
                .forEach(animal -> {
                    world.spawnParticles(ParticleTypes.SMOKE, animal.getX(), animal.getBodyY(0.5), animal.getZ(), 4, 0.05, 0.05, 0.05, 0.01);
                    animal.discard();
                });
        for (BlockPos pos : BlockPos.iterate(center.add(-radius, -1, -radius), center.add(radius, 3, radius))) {
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof BedBlock) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            } else if (state.isOf(Blocks.BELL)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            }
            if (world.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                Inventory inv = chest;
                for (int i = 0; i < inv.size(); i++) {
                    inv.setStack(i, ItemStack.EMPTY);
                }
                chest.markDirty();
            }
        }
    }

    private void spawnWhiteEyes(ServerWorld world, BlockPos center, int radius) {
        if (!Herobrine.corruptionStage(world).atLeast(CorruptionStage.CORRUPTION)) {
            return;
        }
        BlockPos pos = center.add(random.nextInt(radius) - radius / 2, 0, random.nextInt(radius) - radius / 2);
        WhiteEyesAnimalHelper.spawn(world, pos, 2 + random.nextInt(2));
    }

    public record StructureMarker(Identifier id, RegistryKey<World> world, BlockPos pos, long createdTick) {
    }
}
