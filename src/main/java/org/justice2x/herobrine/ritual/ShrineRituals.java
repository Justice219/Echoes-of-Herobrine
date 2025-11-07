package org.justice2x.herobrine.ritual;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.SpawnReason;
import net.minecraft.world.World;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.config.ConfigService;

/**
 * Handles classic shrine-based summoning (netherrack over gold blocks).
 */
public final class ShrineRituals {

    private static final double SHOUT_RADIUS_SQUARED = 96 * 96;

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
        shoutLightning(world, netherrack);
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

    private static void shoutLightning(ServerWorld world, BlockPos netherrack) {
        Vec3d center = Vec3d.ofCenter(netherrack);
        MutableText message = Text.literal("[Echoes] Lightning slams into the shrine!").formatted(Formatting.LIGHT_PURPLE);
        world.getPlayers(player -> player.squaredDistanceTo(center) <= SHOUT_RADIUS_SQUARED).forEach(player ->
                player.sendMessage(message.copy(), false)
        );
    }
}
