package org.justice2x.herobrine.structure;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.CorruptionStage;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class CorruptionStructureSpawner {

    private final Random random = new Random();
    private final java.util.Map<RegistryKey<World>, Set<Long>> generated = new HashMap<>();

    public void tick(MinecraftServer server) {
        if (!Herobrine.isSummoned()) {
            return;
        }
        ServerWorld world = server.getOverworld();
        long time = world.getTime();
        if (time % 200 != 0) {
            return;
        }
        CorruptionStage stage = Herobrine.corruptionStage(world);
        if (stage == CorruptionStage.DORMANT) {
            return;
        }
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
        if (players.isEmpty()) {
            return;
        }
        if (random.nextFloat() > stageSpawnChance(stage)) {
            return;
        }

        ServerPlayerEntity pivot = players.get(random.nextInt(players.size()));
        BlockPos candidate = pivot.getBlockPos().add(random.nextInt(96) - 48, 0, random.nextInt(96) - 48);
        BlockPos surface = world.getTopPosition(Heightmap.Type.WORLD_SURFACE, candidate);
        ChunkPos chunkPos = new ChunkPos(surface);

        Set<Long> used = generated.computeIfAbsent(world.getRegistryKey(), key -> new HashSet<>());
        if (used.contains(chunkPos.toLong())) {
            return;
        }
        if (!world.isChunkLoaded(chunkPos.getStartPos())) {
            return;
        }

        boolean placed = switch (stage) {
            case OMEN -> generateAbandonedShrine(world, surface);
            case ESCALATION -> generateRedstoneScribble(world, surface);
            case CORRUPTION -> generateVoidRift(world, surface);
            default -> false;
        };
        if (placed) {
            used.add(chunkPos.toLong());
        }
    }

    private double stageSpawnChance(CorruptionStage stage) {
        return switch (stage) {
            case OMEN -> 0.12;
            case ESCALATION -> 0.18;
            case CORRUPTION -> 0.3;
            default -> 0.0;
        };
    }

    private boolean generateAbandonedShrine(ServerWorld world, BlockPos pos) {
        BlockPos ground = pos.down();
        if (!isPlacementSafe(world, ground)) {
            return false;
        }
        place(world, ground, Blocks.MOSSY_COBBLESTONE);
        place(world, ground.up(), Blocks.AIR);
        BlockPos center = ground.up();
        place(world, center, Blocks.GOLD_BLOCK);
        for (Direction dir : Direction.Type.HORIZONTAL) {
            place(world, center.offset(dir), Blocks.GOLD_BLOCK);
        }
        place(world, center.up(), Blocks.NETHERRACK);
        place(world, center.up().add(0, 1, 0), Blocks.SOUL_FIRE);
        place(world, center.north(2), Blocks.CANDLE);
        place(world, center.south(2), Blocks.CANDLE);
        place(world, center.east(2), Blocks.CRACKED_STONE_BRICKS);
        place(world, center.west(2), Blocks.CRACKED_STONE_BRICKS);
        return true;
    }

    private boolean generateRedstoneScribble(ServerWorld world, BlockPos pos) {
        BlockPos ground = pos.down();
        if (!isPlacementSafe(world, ground)) {
            return false;
        }
        for (int i = 0; i < 12; i++) {
            BlockPos dustPos = ground.up().add(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
            place(world, dustPos, Blocks.REDSTONE_WIRE);
        }
        place(world, ground.up().add(1, 0, 0), Blocks.REPEATER);
        place(world, ground.up().add(-1, 0, 0), Blocks.REDSTONE_TORCH);
        return true;
    }

    private boolean generateVoidRift(ServerWorld world, BlockPos pos) {
        BlockPos ground = pos.down();
        if (!isPlacementSafe(world, ground)) {
            return false;
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos target = ground.up().add(x, 0, z);
                if (Math.abs(x) == 1 || Math.abs(z) == 1) {
                    place(world, target, Blocks.CRYING_OBSIDIAN);
                } else {
                    place(world, target, Blocks.SOUL_FIRE);
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            BlockPos tendril = ground.up().add(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
            place(world, tendril, Blocks.NETHERRACK);
        }
        return true;
    }

    private boolean isPlacementSafe(ServerWorld world, BlockPos ground) {
        if (!world.getBlockState(ground).isSolidBlock(world, ground)) {
            return false;
        }
        if (Herobrine.claimService().isProtected(world, ground, null)) {
            return false;
        }
        return world.getDimension().natural();
    }

    private void place(ServerWorld world, BlockPos pos, Block block) {
        BlockState state = block.getDefaultState();
        world.setBlockState(pos, state, Block.NOTIFY_ALL);
    }

}
