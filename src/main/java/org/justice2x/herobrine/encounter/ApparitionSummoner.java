package org.justice2x.herobrine.encounter;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import org.justice2x.herobrine.entity.HerobrineApparitionEntity;
import org.justice2x.herobrine.entity.HerobrineEntities;

/**
 * Manages apparition entity spawning for manifestation modules that carry the {@code apparition} tag.
 */
public final class ApparitionSummoner {

    private ApparitionSummoner() {
    }

    public static void spawn(EncounterDefinition definition, EncounterContext context) {
        if (!definition.tuning().tags().contains("apparition") || context.server() == null) {
            return;
        }
        ServerWorld world = context.hasPlayer()
                ? (ServerWorld) context.player().getEntityWorld()
                : context.server().getOverworld();

        HerobrineApparitionEntity apparition = HerobrineEntities.HEROBRINE_APPARITION.create(world, SpawnReason.EVENT);
        if (apparition == null) {
            return;
        }
        ServerPlayerEntity targetPlayer = context.player();
        apparition.configure(targetPlayer, context.persona(), definition.id(), definition.tuning().durationTicks());
        Vec3d spawnPos = targetPlayer != null
                ? computeSpawnPos(definition, world, targetPlayer)
                : context.source().getPosition();
        Vec2f rotation = context.source().getRotation();
        float yaw = targetPlayer != null ? facePlayerYaw(spawnPos, targetPlayer) : rotation.x;
        float pitch = targetPlayer != null ? 0.0f : rotation.y;
        apparition.refreshPositionAndAngles(spawnPos.x, spawnPos.y, spawnPos.z, yaw, pitch);
        world.spawnEntity(apparition);
        if (targetPlayer != null) {
            targetPlayer.playSound(SoundEvents.ENTITY_ENDERMAN_STARE, 0.4f, 0.5f);
        }
    }

    private static Vec3d computeSpawnPos(EncounterDefinition def, ServerWorld world, ServerPlayerEntity player) {
        var tags = def.tuning().tags();
        if (tags.contains("workbench_stare")) {
            Vec3d pos = locateWorkbenchSpot(world, player);
            if (pos != null) {
                return pos;
            }
        }
        if (tags.contains("window_watch")) {
            Vec3d pos = locateWindowSpot(world, player);
            if (pos != null) {
                return pos;
            }
        }
        if (tags.contains("mining_overwatch")) {
            Vec3d pos = locateMiningSpot(player);
            if (pos != null) {
                return pos;
            }
        }
        return new Vec3d(player.getX() - 1.5, player.getBodyY(0.65), player.getZ() - 1.5);
    }

    private static Vec3d locateWorkbenchSpot(ServerWorld world, ServerPlayerEntity player) {
        BlockPos origin = player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(origin.add(-4, -1, -4), origin.add(4, 2, 4))) {
            BlockState state = world.getBlockState(pos);
            if (!state.isOf(Blocks.CRAFTING_TABLE)) {
                continue;
            }
            double dist = pos.getSquaredDistance(origin);
            if (dist < bestDist) {
                bestDist = dist;
                best = pos.toImmutable();
            }
        }
        if (best == null) {
            return null;
        }
        Vec3d center = Vec3d.ofCenter(best);
        Vec3d toPlayer = new Vec3d(player.getX(), player.getBodyY(0.5), player.getZ()).subtract(center).normalize();
        if (toPlayer.lengthSquared() < 0.01) {
            toPlayer = player.getRotationVec(1.0f).normalize();
        }
        return center.add(toPlayer.multiply(-1.2)).add(0, 0.2, 0);
    }

    private static Vec3d locateWindowSpot(ServerWorld world, ServerPlayerEntity player) {
        BlockPos origin = player.getBlockPos();
        BlockPos best = null;
        Direction outward = Direction.NORTH;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(origin.add(-5, -1, -5), origin.add(5, 2, 5))) {
            BlockState state = world.getBlockState(pos);
            Block block = state.getBlock();
            if (!(block == Blocks.GLASS || block == Blocks.GLASS_PANE)) {
                continue;
            }
            for (Direction dir : Direction.Type.HORIZONTAL) {
                BlockPos outside = pos.offset(dir);
                if (world.getBlockState(outside).isAir() && !world.getBlockState(pos.offset(dir.getOpposite())).isAir()) {
                    double dist = pos.getSquaredDistance(origin);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = pos.toImmutable();
                        outward = dir;
                    }
                    break;
                }
            }
        }
        if (best == null) {
            return null;
        }
        Vec3d center = Vec3d.ofCenter(best);
        Vec3d offset = new Vec3d(outward.getOffsetX(), 0, outward.getOffsetZ()).multiply(1.2);
        return center.add(offset).add(0, 0.1, 0);
    }

    private static Vec3d locateMiningSpot(ServerPlayerEntity player) {
        Vec3d look = player.getRotationVec(1.0f).normalize();
        if (look.lengthSquared() < 0.001) {
            look = new Vec3d(0, 0, -1);
        }
        Vec3d base = new Vec3d(player.getX(), player.getBodyY(0.2), player.getZ());
        return base.add(look.multiply(1.8));
    }

    private static float facePlayerYaw(Vec3d from, ServerPlayerEntity player) {
        Vec3d target = new Vec3d(player.getX(), player.getBodyY(0.5), player.getZ());
        double dx = target.x - from.x;
        double dz = target.z - from.z;
        return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
    }
}
