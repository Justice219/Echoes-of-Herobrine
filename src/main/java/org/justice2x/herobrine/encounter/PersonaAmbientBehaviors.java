package org.justice2x.herobrine.encounter;

import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.entity.HerobrineApparitionEntity;
import org.justice2x.herobrine.entity.HerobrineEntities;

import java.util.Random;

/**
 * Low-frequency ambient behaviors tied to personas/stages.
 */
public final class PersonaAmbientBehaviors {

    private final Random random = new Random();

    public void tick(MinecraftServer server) {
        if (!Herobrine.isSummoned() || server.getPlayerManager().getPlayerList().isEmpty()) {
            return;
        }
        ServerWorld world = server.getOverworld();
        long time = world.getTime();
        if (time % 40 != 0) {
            return;
        }
        CorruptionStage stage = Herobrine.corruptionStage(world);
        if (stage == CorruptionStage.DORMANT) {
            return;
        }
        var players = server.getPlayerManager().getPlayerList();
        for (ServerPlayerEntity player : players) {
            if (player.isSpectator()) {
                continue;
            }
            EncounterPersona persona = Herobrine.encounterDirector().resolvePersona(player.getUuid());
            if (stage.atLeast(CorruptionStage.OMEN)) {
                maybeFootsteps(world, player);
                maybeTreeWatcher(world, player, stage);
            }
            if (stage.atLeast(CorruptionStage.ESCALATION)) {
                maybeBedsideApparition(world, player, persona);
                maybeRunner(world, player);
                maybeShadowFollower(world, player);
            }
            if (stage.atLeast(CorruptionStage.CORRUPTION)) {
                maybeHunterTap(world, player, persona);
                maybeCorruptGround(world, player);
            }
        }
    }

    private void maybeFootsteps(ServerWorld world, ServerPlayerEntity player) {
        if (random.nextFloat() > 0.08f) {
            return;
        }
        Vec3d base = new Vec3d(player.getX(), player.getY(), player.getZ());
        Vec3d look = player.getRotationVec(1.0f).normalize().multiply(-1.2);
        Vec3d pos = base.add(look.x, 0.1, look.z);
        world.spawnParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 1, 0.05, 0, 0.05, 0.0);
        world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLOCK_GRASS_STEP, SoundCategory.HOSTILE, 0.4f, 0.6f);
    }

    private void maybeTreeWatcher(ServerWorld world, ServerPlayerEntity player, CorruptionStage stage) {
        if (random.nextFloat() > 0.05f) {
            return;
        }
        BlockPos base = player.getBlockPos();
        BlockPos offset = base.add(random.nextInt(12) - 6, 0, random.nextInt(12) - 6);
        BlockPos surface = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, offset);
        BlockState ground = world.getBlockState(surface.down());
        if (!ground.isOpaque()) {
            return;
        }
        Vec3d pos = Vec3d.ofBottomCenter(surface);
        spawnEphemeralApparition(world, player, pos, stage == CorruptionStage.OMEN ? 40 : 70, null);
    }

    private void maybeBedsideApparition(ServerWorld world, ServerPlayerEntity player, EncounterPersona persona) {
        if (random.nextFloat() > 0.03f) {
            return;
        }
        if (!world.isNight()) {
            return;
        }
        if (persona == EncounterPersona.HUNTER) {
            return;
        }
        BlockPos bedPos = findNearbyBed(world, player.getBlockPos(), 3);
        if (bedPos == null) {
            return;
        }
        spawnEphemeralApparition(world, player, Vec3d.ofBottomCenter(bedPos.up()), 60, null);
    }

    private void maybeHunterTap(ServerWorld world, ServerPlayerEntity player, EncounterPersona persona) {
        if (persona != EncounterPersona.HUNTER) {
            return;
        }
        if (random.nextFloat() > 0.05f) {
            return;
        }
        float damage = 1.0f;
        player.damage(world, world.getDamageSources().generic(), damage);
        Vec3d push = player.getRotationVec(1.0f).multiply(-0.3);
        player.addVelocity(push.x, 0.05, push.z);
        player.velocityModified = true;
    }

    private void maybeCorruptGround(ServerWorld world, ServerPlayerEntity player) {
        if (!Herobrine.configService().config().corruptionDestructive()) {
            return;
        }
        if (random.nextFloat() > 0.02f) {
            return;
        }
        BlockPos target = player.getBlockPos().add(random.nextInt(5) - 2, -1, random.nextInt(5) - 2);
        BlockState state = world.getBlockState(target);
        if (state.isAir()) {
            return;
        }
        world.setBlockState(target, net.minecraft.block.Blocks.NETHERRACK.getDefaultState());
        world.spawnParticles(ParticleTypes.ASH, target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
    }

    private void maybeRunner(ServerWorld world, ServerPlayerEntity player) {
        if (random.nextFloat() > 0.04f) {
            return;
        }
        Vec3d away = player.getRotationVec(1.0f).rotateY((float) Math.toRadians(random.nextBoolean() ? 70 : -70)).normalize();
        Vec3d pos = new Vec3d(player.getX(), player.getY(), player.getZ()).add(away.multiply(10 + random.nextInt(6))).add(0, 0.2, 0);
        spawnEphemeralApparition(world, player, pos, 50, vec -> away.multiply(0.15));
    }

    private void maybeShadowFollower(ServerWorld world, ServerPlayerEntity player) {
        if (random.nextFloat() > 0.05f) {
            return;
        }
        Vec3d pos = new Vec3d(player.getX(), player.getY(), player.getZ()).add(0, 0.2, 0);
        spawnEphemeralApparition(world, player, pos, 80, vec -> player.getRotationVec(1.0f).multiply(-0.02));
    }

    private BlockPos findNearbyBed(ServerWorld world, BlockPos origin, int radius) {
        for (BlockPos pos : BlockPos.iterate(origin.add(-radius, -1, -radius), origin.add(radius, 1, radius))) {
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof BedBlock) {
                return pos.toImmutable();
            }
        }
        return null;
    }

    private boolean isProtected(ServerWorld world, BlockPos pos, ServerPlayerEntity player) {
        return Herobrine.claimService().isProtected(world, pos, player != null ? player.getUuid() : null);
    }

    private void spawnEphemeralApparition(ServerWorld world, ServerPlayerEntity player, Vec3d pos, int durationTicks, java.util.function.Function<Vec3d, Vec3d> velocityFn) {
        HerobrineApparitionEntity apparition = HerobrineEntities.HEROBRINE_APPARITION.create(world, SpawnReason.EVENT);
        if (apparition == null) {
            return;
        }
        apparition.configure(player, Herobrine.encounterDirector().resolvePersona(player.getUuid()),
                Identifier.of(Herobrine.MOD_ID, "ambient/sighting"), durationTicks, false);
        apparition.setPosition(pos.x, pos.y, pos.z);
        if (velocityFn != null) {
            Vec3d velocity = velocityFn.apply(pos);
            apparition.setVelocity(velocity.x, velocity.y, velocity.z);
        }
        world.spawnEntity(apparition);
    }
}
