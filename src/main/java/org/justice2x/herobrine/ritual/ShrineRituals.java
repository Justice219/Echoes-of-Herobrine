package org.justice2x.herobrine.ritual;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.config.ConfigService;
import org.justice2x.herobrine.encounter.EncounterContext;
import org.justice2x.herobrine.encounter.EncounterDirector;

/**
 * Handles classic shrine-based summoning (netherrack over gold blocks).
 */
public final class ShrineRituals {

    private static final Identifier SHRINE_MODULE = Identifier.of(Herobrine.MOD_ID, "shrine_manifest");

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
            if (!player.getStackInHand(hand).isOf(Items.FLINT_AND_STEEL)) {
                return ActionResult.PASS;
            }

            BlockPos pos = hitResult.getBlockPos();
            BlockState state = world.getBlockState(pos);
            if (!state.isOf(Blocks.NETHERRACK)) {
                return ActionResult.PASS;
            }

            net.minecraft.server.world.ServerWorld serverWorld = (net.minecraft.server.world.ServerWorld) world;
            if (!isShrineStructure(serverWorld, pos)) {
                return ActionResult.PASS;
            }

            ignite(serverWorld, pos);
            summonHerobrine(serverPlayer, serverWorld, pos);
            return ActionResult.SUCCESS;
        });
    }

    private static boolean isShrineStructure(World world, BlockPos netherrack) {
        BlockPos base = netherrack.down();
        BlockState baseState = world.getBlockState(base);
        if (!baseState.isOf(Blocks.GOLD_BLOCK)) {
            return false;
        }
        BlockPos[] ring = new BlockPos[]{
                base.north(),
                base.south(),
                base.east(),
                base.west()
        };
        for (BlockPos blockPos : ring) {
            if (!world.getBlockState(blockPos).isOf(Blocks.GOLD_BLOCK)) {
                return false;
            }
        }
        return true;
    }

    private static void ignite(net.minecraft.server.world.ServerWorld world, BlockPos netherrack) {
        BlockPos firePos = netherrack.up();
        BlockState fire = Blocks.FIRE.getDefaultState();
        if (world.getBlockState(firePos).isAir()) {
            world.setBlockState(firePos, fire, Block.NOTIFY_ALL);
        }
        LightningEntity lightning = new LightningEntity(EntityType.LIGHTNING_BOLT, world);
        lightning.refreshPositionAfterTeleport(firePos.getX() + 0.5, firePos.getY(), firePos.getZ() + 0.5);
        lightning.setCosmetic(true);
        world.spawnEntity(lightning);
    }

    private static void summonHerobrine(ServerPlayerEntity player, net.minecraft.server.world.ServerWorld world, BlockPos altarPos) {
        EncounterDirector director = Herobrine.encounterDirector();
        var server = world.getServer();
        var source = player.getCommandSource();
        var context = new EncounterContext(
                server,
                player,
                source,
                director.resolvePersona(player.getUuid()),
                director.isSandbox(player.getUuid())
        );
        boolean triggered = director.trigger(SHRINE_MODULE, context);
        long time = world.getTime();
        Herobrine.suspicionTracker().adjustPlayer(player.getUuid(), 20, time, "shrine_summon");

        if (!triggered) {
            player.sendMessage(
                    net.minecraft.text.Text.literal("[Echoes] The shrine hums, but nothing answers...").formatted(net.minecraft.util.Formatting.GRAY),
                    false
            );
        }
    }
}
