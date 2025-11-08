package org.justice2x.herobrine.ritual;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.config.ConfigService;
import org.justice2x.herobrine.entity.HerobrineApparitionEntity;
import org.justice2x.herobrine.entity.HerobrineEntities;

/**
 * Handles classic shrine-based summoning (netherrack over gold blocks).
 */
public final class ShrineRituals {

    private static final double SHOUT_RADIUS_SQUARED = 96 * 96;
    private static final Identifier SHRINE_MANIFEST = Identifier.of(Herobrine.MOD_ID, "echoes/encounters/shrine_manifest");

    private ShrineRituals() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClient() || !(player instanceof ServerPlayerEntity serverPlayer)) {
                return ActionResult.PASS;
            }
            ConfigService config = Herobrine.configService();
            if (!config.shrineEnabled()) {
                return ActionResult.PASS;
            }
            if (!Herobrine.ritualManager().isActivationItem(player.getStackInHand(hand))) {
                return ActionResult.PASS;
            }

            BlockPos pos = hitResult.getBlockPos();
            net.minecraft.server.world.ServerWorld serverWorld = (net.minecraft.server.world.ServerWorld) world;
            ActionResult result = Herobrine.ritualManager().attempt(serverPlayer, hand, pos);
            if (result == ActionResult.SUCCESS) {
                ignite(serverWorld, pos, serverPlayer);
            }
            return result;
        });
    }

    private static void ignite(ServerWorld world, BlockPos netherrack, ServerPlayerEntity activator) {
        BlockPos firePos = netherrack.up();
        BlockState fire = Blocks.FIRE.getDefaultState();
        if (Herobrine.claimService().isProtected(world, firePos, activator.getUuid())) {
            Herobrine.telemetry().recordClaimBlock("shrine");
            return;
        }
        ensureFireLit(world, firePos, fire);
        spawnLightning(world, firePos);
        ensureFireLit(world, firePos, fire);
        joltNearbyPlayers(world, netherrack);
        summonShrineApparition(world, netherrack, activator);
    }

    private static void ensureFireLit(ServerWorld world, BlockPos firePos, BlockState fire) {
        world.setBlockState(firePos, fire, Block.NOTIFY_ALL);
        world.scheduleBlockTick(firePos, fire.getBlock(), 1);
    }

    private static void spawnLightning(ServerWorld world, BlockPos firePos) {
        LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.TRIGGERED);
        if (lightning == null) {
            return;
        }
        lightning.refreshPositionAfterTeleport(firePos.getX() + 0.5, firePos.getY(), firePos.getZ() + 0.5);
        world.spawnEntity(lightning);
    }

    private static void joltNearbyPlayers(ServerWorld world, BlockPos netherrack) {
        Vec3d center = Vec3d.ofCenter(netherrack);
        world.getPlayers(player -> player.squaredDistanceTo(center) <= SHOUT_RADIUS_SQUARED).forEach(player ->
                player.playSound(SoundEvents.ENTITY_WITHER_SPAWN, 0.6f, 0.7f)
        );
    }

    private static void summonShrineApparition(ServerWorld world, BlockPos netherrack, ServerPlayerEntity activator) {
        HerobrineApparitionEntity apparition = HerobrineEntities.HEROBRINE_APPARITION.create(world, SpawnReason.EVENT);
        if (apparition == null) {
            return;
        }
        apparition.configure(null, Herobrine.encounterDirector().resolvePersona(activator.getUuid()),
                SHRINE_MANIFEST, 100, false);
        double x = netherrack.getX() + 0.5;
        double y = netherrack.getY() + 1.15;
        double z = netherrack.getZ() + 0.5;
        apparition.refreshPositionAndAngles(x, y, z, activator.getHeadYaw(), 0.0f);
        Direction flee = activator.getHorizontalFacing().getOpposite();
        Vec3d baseDirection = new Vec3d(flee.getOffsetX(), 0.05, flee.getOffsetZ());
        Vec3d escape = baseDirection.lengthSquared() < 1.0e-4 ? new Vec3d(0.0, 0.05, 0.0) : baseDirection.normalize().multiply(0.25);
        apparition.setVelocity(escape);
        apparition.lookAtEntity(activator, 40.0f, 40.0f);
        world.spawnEntity(apparition);
        world.playSound(null, x, y, z, SoundEvents.ENTITY_ENDERMAN_SCREAM, SoundCategory.HOSTILE, 0.8f, 0.45f);
        world.spawnParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, y + 0.4, z, 12, 0.25, 0.2, 0.25, 0.01);
    }
}
