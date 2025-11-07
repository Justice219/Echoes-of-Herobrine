package org.justice2x.herobrine.encounter;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SignBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import org.justice2x.herobrine.Herobrine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Handles lightweight world alterations for manifestations that need physical breadcrumbs
 * (PRD §Experience Overview / canon Herobrine behaviors).
 */
final class EnvironmentalManifestations {

    private static final List<String[]> SIGN_VARIANTS = List.of(
            new String[]{"", "STOP", "NOW", ""},
            new String[]{"", "HE IS", "HERE", ""},
            new String[]{"LEAVE", "", "THIS", "PLACE"},
            new String[]{"NO", "EYES", "LEFT", ""},
            new String[]{"", "SEES", "YOU", "..."},
            new String[]{"", "", "", ""},
            new String[]{"WAKE", "UP", "", ""},
            new String[]{"", "PLAYERS", "WATCH", ""}
    );

    private EnvironmentalManifestations() {
    }

    static void apply(EncounterDefinition definition, EncounterContext context) {
        if (context.server() == null) {
            return;
        }
        SetAccessor tags = new SetAccessor(definition.tuning().tags());
        if (!tags.containsInteresting()) {
            return;
        }
        ServerWorld world = resolveWorld(context);
        BlockPos anchor = resolveAnchor(context);
        UUID actor = context.hasPlayer() ? context.player().getUuid() : null;

        boolean acted = false;
        if (tags.hasOmenSign()) {
            acted |= spawnSign(world, anchor, actor, tags.isBlankSign());
        }
        if (tags.hasLeaflessTree()) {
            acted |= stripNearbyTree(world, anchor, actor);
        }
        if (!acted) {
            Herobrine.LOGGER.debug("[Echoes] Manifestation '{}' had no environmental effect (tags={}).",
                    definition.id(), definition.tuning().tags());
        }
    }

    private static ServerWorld resolveWorld(EncounterContext context) {
        if (context.hasPlayer()) {
            return (ServerWorld) context.player().getEntityWorld();
        }
        return context.server().getOverworld();
    }

    private static BlockPos resolveAnchor(EncounterContext context) {
        if (context.hasPlayer()) {
            ServerPlayerEntity player = context.player();
            return player.getBlockPos();
        }
        return BlockPos.ofFloored(context.source().getPosition());
    }

    private static boolean spawnSign(ServerWorld world, BlockPos anchor, UUID actor, boolean blank) {
        net.minecraft.util.math.random.Random random = world.getRandom();
        for (int attempt = 0; attempt < 10; attempt++) {
            int radius = 6;
            int dx = random.nextInt(radius * 2 + 1) - radius;
            int dz = random.nextInt(radius * 2 + 1) - radius;
            int x = anchor.getX() + dx;
            int z = anchor.getZ() + dz;
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);
            BlockPos signPos = new BlockPos(x, y, z);
            BlockPos support = signPos.down();
            BlockState supportState = world.getBlockState(support);
            if (!supportState.isSideSolidFullSquare(world, support, Direction.UP)) {
                continue;
            }
            if (!world.getBlockState(signPos).isAir()) {
                continue;
            }
            if (Herobrine.claimService().isProtected(world, signPos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                continue;
            }
            int rotation = random.nextInt(16);
            BlockState state = Blocks.OAK_SIGN.getDefaultState()
                    .with(SignBlock.ROTATION, rotation);
            world.setBlockState(signPos, state, Block.NOTIFY_ALL);
            configureSign(world, signPos, blank ? new String[]{"", "", "", ""} : randomSignLines(random));
            return true;
        }
        return false;
    }

    private static void configureSign(ServerWorld world, BlockPos signPos, String[] lines) {
        BlockEntity blockEntity = world.getBlockEntity(signPos);
        if (!(blockEntity instanceof SignBlockEntity sign)) {
            return;
        }
        SignText front = sign.getFrontText();
        SignText back = sign.getBackText();
        for (int i = 0; i < Math.min(lines.length, 4); i++) {
            Text message = lines[i].isEmpty() ? Text.empty() : Text.literal(lines[i]);
            front = front.withMessage(i, message);
            back = back.withMessage(i, message);
        }
        sign.setText(front, true);
        sign.setText(back, false);
        sign.markDirty();
        world.updateListeners(signPos, sign.getCachedState(), sign.getCachedState(), Block.NOTIFY_ALL);
    }

    private static String[] randomSignLines(net.minecraft.util.math.random.Random random) {
        return SIGN_VARIANTS.get(random.nextInt(SIGN_VARIANTS.size()));
    }

    private static boolean stripNearbyTree(ServerWorld world, BlockPos anchor, UUID actor) {
        Optional<BlockPos> logPos = findNearestLog(world, anchor, 7);
        if (logPos.isEmpty()) {
            return false;
        }
        BlockPos trunk = logPos.get();
        List<BlockPos> leaves = collectLeaves(world, trunk, 5);
        if (leaves.isEmpty()) {
            return false;
        }
        int removed = 0;
        for (BlockPos leaf : leaves) {
            if (removed >= 72) {
                break;
            }
            if (Herobrine.claimService().isProtected(world, leaf, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                continue;
            }
            BlockState state = world.getBlockState(leaf);
            if (!state.isIn(BlockTags.LEAVES)) {
                continue;
            }
            world.setBlockState(leaf, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            removed++;
        }
        if (removed == 0) {
            return false;
        }
        return true;
    }

    private static Optional<BlockPos> findNearestLog(ServerWorld world, BlockPos anchor, int radius) {
        Mutable mutable = new Mutable();
        double closestSq = Double.MAX_VALUE;
        BlockPos best = null;
        for (BlockPos pos : BlockPos.iterate(anchor.add(-radius, -3, -radius), anchor.add(radius, 6, radius))) {
            mutable.set(pos);
            BlockState state = world.getBlockState(mutable);
            if (!state.isIn(BlockTags.LOGS)) {
                continue;
            }
            double dist = mutable.getSquaredDistance(anchor);
            if (dist < closestSq) {
                closestSq = dist;
                best = mutable.toImmutable();
            }
        }
        return Optional.ofNullable(best);
    }

    private static List<BlockPos> collectLeaves(ServerWorld world, BlockPos center, int radius) {
        return StreamSupport.stream(BlockPos.iterateOutwards(center, radius, radius + 1, radius).spliterator(), false)
                .filter(pos -> world.getBlockState(pos).isIn(BlockTags.LEAVES))
                .sorted(Comparator.comparingDouble(pos -> pos.getSquaredDistance(center)))
                .map(BlockPos::toImmutable)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static final class SetAccessor {
        private final java.util.Set<String> tags;

        private SetAccessor(java.util.Set<String> tags) {
            this.tags = tags;
        }

        boolean containsInteresting() {
            return hasOmenSign() || hasLeaflessTree();
        }

        boolean hasOmenSign() {
            return tags.stream().anyMatch(tag -> tag.equalsIgnoreCase("omen_sign"));
        }

        boolean isBlankSign() {
            return tags.stream().anyMatch(tag -> tag.equalsIgnoreCase("sign_blank"));
        }

        boolean hasLeaflessTree() {
            return tags.stream().anyMatch(tag -> tag.equalsIgnoreCase("leafless_tree"));
        }
    }
}
