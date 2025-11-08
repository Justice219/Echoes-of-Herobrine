package org.justice2x.herobrine.encounter;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.SignBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.entity.AreaEffectCloudEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.state.property.Properties;
import org.justice2x.herobrine.Herobrine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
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
        ServerWorld world = resolveWorld(context);
        BlockPos anchor = resolveAnchor(context);
        UUID actor = context.hasPlayer() ? context.player().getUuid() : null;

        boolean acted = false;
        for (String rawTag : definition.tuning().tags()) {
            String tag = rawTag.toLowerCase(Locale.ROOT);
            acted |= applyTag(tag, definition, context, world, anchor, actor);
        }
        if (!acted) {
            Herobrine.LOGGER.debug("[Echoes] Manifestation '{}' had no environmental effect (tags={}).",
                    definition.id(), definition.tuning().tags());
        }
    }

    private static boolean applyTag(String tag, EncounterDefinition definition, EncounterContext context, ServerWorld world, BlockPos anchor, UUID actor) {
        return switch (tag) {
            case "agriculture" -> wiltCrops(world, anchor, actor);
            case "apparition" -> true;
            case "armor" -> damageArmor(context.player());
            case "audio" -> playSound(world, anchor, SoundEvents.AMBIENT_CAVE.value(), 0.9f);
            case "base", "structure" -> spawnParticles(world, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, anchor, 14, 0.4);
            case "beacon" -> strikeLightning(world, anchor);
            case "breath" -> {
                spawnParticles(world, ParticleTypes.SCULK_SOUL, anchor, 20, 0.3);
                applyEffect(context.player(), new StatusEffectInstance(StatusEffects.DARKNESS, 120, 0));
                yield true;
            }
            case "campfire" -> disturbCampfire(world, anchor, actor);
            case "cauldron" -> taintCauldron(world, anchor, actor);
            case "chest_mischief" -> chestMischief(world, anchor, actor);
            case "chill" -> {
                spawnParticles(world, ParticleTypes.SNOWFLAKE, anchor, 18, 0.25);
                applyEffect(context.player(), new StatusEffectInstance(StatusEffects.SLOWNESS, 140, 1));
                yield true;
            }
            case "classic" -> raiseClassicPillar(world, anchor, actor);
            case "danger" -> {
                spawnParticles(world, ParticleTypes.FLAME, anchor, 20, 0.3);
                applyEffect(context.player(), new StatusEffectInstance(StatusEffects.WITHER, 100, 0));
                yield true;
            }
            case "decay" -> spreadDecay(world, anchor, actor);
            case "desert" -> spawnParticles(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.SAND.getDefaultState()), anchor, 24, 0.5);
            case "environment" -> spawnParticles(world, ParticleTypes.ASH, anchor, 16, 0.5);
            case "fog" -> summonFog(world, anchor, context.player());
            case "footsteps" -> playSound(world, anchor, SoundEvents.BLOCK_GRASS_STEP, 0.8f);
            case "forest", "leafless_tree" -> stripNearbyTree(world, anchor, actor);
            case "glitch", "visual" -> spawnParticles(world, ParticleTypes.END_ROD, anchor, 24, 0.3);
            case "glyph", "journal", "lore" -> spawnParticles(world, ParticleTypes.ENCHANT, anchor, 30, 0.4);
            case "guardian" -> guardianCurse(world, anchor, context.player());
            case "heartbeat" -> playSound(world, anchor, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.2f);
            case "hint" -> sendHint(definition, context);
            case "house_fire" -> ignitePlayerBuild(world, anchor, actor);
            case "inventory" -> shuffleInventory(context.player(), world);
            case "light" -> sparkLights(world, anchor);
            case "mineshaft" -> layStrayRail(world, anchor, actor);
            case "mining_shock" -> disruptMining(world, anchor, actor, context.player());
            case "navigation" -> {
                spawnParticles(world, ParticleTypes.PORTAL, anchor, 16, 0.2);
                applyEffect(context.player(), new StatusEffectInstance(StatusEffects.NAUSEA, 100, 0));
                yield true;
            }
            case "nether" -> spawnParticles(world, ParticleTypes.SOUL_FIRE_FLAME, anchor, 18, 0.3);
            case "ocean" -> spawnParticles(world, ParticleTypes.BUBBLE_COLUMN_UP, anchor, 24, 0.3);
            case "omen_sign" -> spawnSign(world, anchor, actor, false);
            case "outdoor" -> strikeLightning(world, anchor);
            case "particles" -> spawnParticles(world, ParticleTypes.SMOKE, anchor, 18, 0.4);
            case "portal" -> spawnPortal(world, anchor);
            case "redstone" -> fizzleRedstone(world, anchor, actor);
            case "rift" -> spawnRift(world, anchor);
            case "ritual", "shrine" -> flameCircle(world, anchor);
            case "shadow_mine" -> shadowMine(world, anchor, actor);
            case "sand_pyramid" -> sandPyramid(world, anchor, actor);
            case "sign_blank" -> spawnSign(world, anchor, actor, true);
            case "sleep" -> {
                spawnParticles(world, ParticleTypes.WITCH, anchor, 14, 0.2);
                applyEffect(context.player(), new StatusEffectInstance(StatusEffects.NAUSEA, 140, 0));
                yield true;
            }
            case "soul" -> soulDrain(world, anchor, context.player());
            case "stealth" -> {
                spawnParticles(world, ParticleTypes.SMOKE, anchor, 16, 0.3);
                applyEffect(context.player(), new StatusEffectInstance(StatusEffects.BLINDNESS, 80, 0));
                yield true;
            }
            case "storage" -> playSound(world, anchor, SoundEvents.BLOCK_CHEST_OPEN, 0.7f);
            case "storm" -> forceWeather(world, true, true);
            case "torch" -> smokeTorches(world, anchor);
            case "totem" -> totemPulse(world, anchor);
            case "window_knock" -> knockWindow(world, anchor, actor);
            case "workbench_jam" -> jamWorkbench(world, anchor, actor);
            case "tunnel_mark" -> carveTunnelMark(world, anchor, actor);
            case "void" -> voidGrasp(world, anchor, context.player());
            case "village_corruption" -> corruptVillage(world, anchor, actor);
            case "warden" -> wardenWarning(world, anchor, context.player());
            case "weather" -> forceWeather(world, true, false);
            default -> false;
        };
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

    private static boolean wiltCrops(ServerWorld world, BlockPos anchor, UUID actor) {
        return findAndAct(world, anchor, 6, state -> state.isOf(Blocks.FARMLAND) || state.isIn(BlockTags.CROPS), pos -> {
            BlockPos target = world.getBlockState(pos).isIn(BlockTags.CROPS) ? pos.down() : pos;
            if (Herobrine.claimService().isProtected(world, target, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                return false;
            }
            BlockState previous = world.getBlockState(target);
            world.setBlockState(target, Blocks.COARSE_DIRT.getDefaultState(), Block.NOTIFY_ALL);
            spawnBlockParticles(world, target, previous);
            return true;
        });
    }

    private static boolean damageArmor(ServerPlayerEntity player) {
        if (player == null) {
            return false;
        }
        boolean damaged = false;
        EquipmentSlot[] armorSlots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (EquipmentSlot slot : armorSlots) {
            var stack = player.getEquippedStack(slot);
            if (stack.isEmpty() || !stack.isDamageable()) {
                continue;
            }
            stack.damage(1, player, slot);
            damaged = true;
        }
        return damaged;
    }

    private static boolean playSound(ServerWorld world, BlockPos anchor, SoundEvent sound, float volume) {
        world.playSound(null, anchor, sound, SoundCategory.AMBIENT, volume, 1.0f);
        return true;
    }

    private static boolean applyEffect(ServerPlayerEntity player, StatusEffectInstance effect) {
        if (player == null) {
            return false;
        }
        player.addStatusEffect(effect);
        return true;
    }

    private static boolean disturbCampfire(ServerWorld world, BlockPos anchor, UUID actor) {
        return findAndAct(world, anchor, 6, state -> state.getBlock() instanceof CampfireBlock, pos -> {
            BlockState state = world.getBlockState(pos);
            if (!state.get(CampfireBlock.LIT)) {
                return false;
            }
            if (Herobrine.claimService().isProtected(world, pos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                return false;
            }
            world.setBlockState(pos, state.with(CampfireBlock.LIT, false), Block.NOTIFY_ALL);
            CampfireBlock.extinguish(null, world, pos, state);
            return true;
        });
    }

    private static boolean taintCauldron(ServerWorld world, BlockPos anchor, UUID actor) {
        return findAndAct(world, anchor, 6, state -> state.isOf(Blocks.CAULDRON) || state.isOf(Blocks.WATER_CAULDRON) || state.isOf(Blocks.LAVA_CAULDRON), pos -> {
            if (Herobrine.claimService().isProtected(world, pos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                return false;
            }
            world.setBlockState(pos, Blocks.WATER_CAULDRON.getDefaultState(), Block.NOTIFY_ALL);
            world.syncWorldEvent(null, 1047, pos, 0);
            return true;
        });
    }

    private static boolean raiseClassicPillar(ServerWorld world, BlockPos anchor, UUID actor) {
        BlockPos base = anchor.up();
        if (!world.getBlockState(base).isAir()) {
            return false;
        }
        if (Herobrine.claimService().isProtected(world, base, actor)) {
            Herobrine.telemetry().recordClaimBlock("manifestation");
            return false;
        }
        world.setBlockState(base, Blocks.NETHERRACK.getDefaultState(), Block.NOTIFY_ALL);
        BlockPos flame = base.up();
        if (world.getBlockState(flame).isAir()) {
            world.setBlockState(flame, Blocks.FIRE.getDefaultState(), Block.NOTIFY_ALL);
        }
        return true;
    }

    private static boolean spreadDecay(ServerWorld world, BlockPos anchor, UUID actor) {
        int mutated = 0;
        for (BlockPos pos : BlockPos.iterate(anchor.add(-4, -1, -4), anchor.add(4, 1, 4))) {
            if (mutated >= 4) {
                break;
            }
            BlockState state = world.getBlockState(pos);
            if (!state.isOf(Blocks.GRASS_BLOCK)) {
                continue;
            }
            if (Herobrine.claimService().isProtected(world, pos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                continue;
            }
            world.setBlockState(pos, Blocks.PODZOL.getDefaultState(), Block.NOTIFY_ALL);
            mutated++;
        }
        return mutated > 0;
    }

    private static boolean spawnParticles(ServerWorld world, ParticleEffect effect, BlockPos anchor, int count, double spread) {
        Vec3d pos = Vec3d.ofCenter(anchor);
        world.spawnParticles(effect, pos.x, pos.y + 0.5, pos.z, count, spread, 0.1, spread, 0.01);
        return true;
    }

    private static boolean shuffleInventory(ServerPlayerEntity player, ServerWorld world) {
        if (player == null) {
            return false;
        }
        PlayerInventory inventory = player.getInventory();
        int size = inventory.size();
        if (size < 2) {
            return false;
        }
        java.util.Random rand = new java.util.Random(world.getTime());
        int slotA = rand.nextInt(size);
        int slotB = rand.nextInt(size);
        if (slotA == slotB) {
            return false;
        }
        ItemStack stackA = inventory.getStack(slotA);
        ItemStack stackB = inventory.getStack(slotB);
        inventory.setStack(slotA, stackB);
        inventory.setStack(slotB, stackA);
        player.playerScreenHandler.sendContentUpdates();
        return true;
    }

    private static boolean sparkLights(ServerWorld world, BlockPos anchor) {
        spawnParticles(world, ParticleTypes.ELECTRIC_SPARK, anchor, 20, 0.4);
        return playSound(world, anchor, SoundEvents.BLOCK_REDSTONE_TORCH_BURNOUT, 0.6f);
    }

    private static boolean layStrayRail(ServerWorld world, BlockPos anchor, UUID actor) {
        for (BlockPos pos : BlockPos.iterate(anchor.add(-3, -1, -3), anchor.add(3, 1, 3))) {
            if (!world.getBlockState(pos).isAir()) {
                continue;
            }
            BlockPos below = pos.down();
            if (!world.getBlockState(below).isSideSolidFullSquare(world, below, Direction.UP)) {
                continue;
            }
            if (Herobrine.claimService().isProtected(world, pos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                continue;
            }
            world.setBlockState(pos, Blocks.RAIL.getDefaultState(), Block.NOTIFY_ALL);
            return true;
        }
        return false;
    }

    private static boolean spawnPortal(ServerWorld world, BlockPos anchor) {
        spawnParticles(world, ParticleTypes.PORTAL, anchor, 32, 0.6);
        return playSound(world, anchor, SoundEvents.BLOCK_PORTAL_AMBIENT, 0.8f);
    }

    private static boolean fizzleRedstone(ServerWorld world, BlockPos anchor, UUID actor) {
        return findAndAct(world, anchor, 6, state -> state.contains(Properties.LIT), pos -> {
            if (Herobrine.claimService().isProtected(world, pos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                return false;
            }
            BlockState state = world.getBlockState(pos);
            world.setBlockState(pos, state.cycle(Properties.LIT), Block.NOTIFY_ALL);
            world.syncWorldEvent(null, 1009, pos, 0);
            return true;
        });
    }

    private static boolean spawnRift(ServerWorld world, BlockPos anchor) {
        AreaEffectCloudEntity cloud = new AreaEffectCloudEntity(world, anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5);
        cloud.setParticleType(ParticleTypes.CAMPFIRE_COSY_SMOKE);
        cloud.setRadius(2.0f);
        cloud.setDuration(80);
        return world.spawnEntity(cloud);
    }

    private static boolean flameCircle(ServerWorld world, BlockPos anchor) {
        Vec3d center = Vec3d.ofCenter(anchor);
        for (int i = 0; i < 16; i++) {
            double angle = (Math.PI * 2 * i) / 16.0;
            double radius = 2.2;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            world.spawnParticles(ParticleTypes.FLAME, x, center.y + 0.2, z, 1, 0, 0, 0, 0.0);
        }
        return true;
    }

    private static boolean soulDrain(ServerWorld world, BlockPos anchor, ServerPlayerEntity player) {
        spawnParticles(world, ParticleTypes.SOUL, anchor, 28, 0.3);
        applyEffect(player, new StatusEffectInstance(StatusEffects.WEAKNESS, 160, 0));
        return true;
    }

    private static boolean smokeTorches(ServerWorld world, BlockPos anchor) {
        spawnParticles(world, ParticleTypes.SMOKE, anchor, 16, 0.5);
        return playSound(world, anchor, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.4f);
    }

    private static boolean ignitePlayerBuild(ServerWorld world, BlockPos anchor, UUID actor) {
        BlockPos origin = anchor;
        for (BlockPos pos : BlockPos.iterate(origin.add(-6, -1, -6), origin.add(6, 3, 6))) {
            BlockState state = world.getBlockState(pos);
            if (!state.isIn(BlockTags.PLANKS)) {
                continue;
            }
            BlockPos firePos = pos.up();
            if (!world.getBlockState(firePos).isAir()) {
                continue;
            }
            if (Herobrine.claimService().isProtected(world, pos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                continue;
            }
            world.setBlockState(firePos, Blocks.FIRE.getDefaultState(), Block.NOTIFY_ALL);
            world.playSound(null, firePos, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 0.6f, 0.8f);
            return true;
        }
        return false;
    }

    private static boolean sandPyramid(ServerWorld world, BlockPos anchor, UUID actor) {
        int topY = world.getTopY(Heightmap.Type.WORLD_SURFACE, anchor.getX(), anchor.getZ());
        BlockPos surface = new BlockPos(anchor.getX(), topY, anchor.getZ());
        boolean placed = false;
        for (int level = 0; level < 3; level++) {
            int radius = 2 - level;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) > radius * 2) {
                        continue;
                    }
                    BlockPos target = surface.add(dx, level, dz);
                    if (Herobrine.claimService().isProtected(world, target, actor)) {
                        Herobrine.telemetry().recordClaimBlock("manifestation");
                        continue;
                    }
                    BlockState block = level == 0 ? Blocks.SANDSTONE.getDefaultState() : Blocks.SAND.getDefaultState();
                    world.setBlockState(target, block, Block.NOTIFY_ALL);
                    placed = true;
                }
            }
        }
        BlockPos tip = surface.up(3);
        if (!Herobrine.claimService().isProtected(world, tip, actor)) {
            world.setBlockState(tip, Blocks.REDSTONE_TORCH.getDefaultState(), Block.NOTIFY_ALL);
            placed = true;
        } else {
            Herobrine.telemetry().recordClaimBlock("manifestation");
        }
        return placed;
    }

    private static boolean shadowMine(ServerWorld world, BlockPos anchor, UUID actor) {
        net.minecraft.util.math.random.Random random = world.getRandom();
        BlockPos start = anchor.add(random.nextBoolean() ? 2 : -2, 0, random.nextBoolean() ? 2 : -2);
        boolean acted = false;
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                acted |= carveShadowColumn(world, start.add(x, 0, z), actor);
            }
        }
        return acted;
    }

    private static boolean carveShadowColumn(ServerWorld world, BlockPos pos, UUID actor) {
        boolean mutated = false;
        for (int y = 0; y < 5; y++) {
            BlockPos target = pos.down(y);
            if (Herobrine.claimService().isProtected(world, target, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                continue;
            }
            BlockState state = world.getBlockState(target);
            if (state.isAir()) {
                continue;
            }
            world.setBlockState(target, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            mutated = true;
        }
        BlockPos bottom = pos.down(5);
        if (!Herobrine.claimService().isProtected(world, bottom, actor)) {
            world.setBlockState(bottom, Blocks.CAMPFIRE.getDefaultState(), Block.NOTIFY_ALL);
            mutated = true;
        } else {
            Herobrine.telemetry().recordClaimBlock("manifestation");
        }
        return mutated;
    }

    private static boolean carveTunnelMark(ServerWorld world, BlockPos anchor, UUID actor) {
        net.minecraft.util.math.random.Random random = world.getRandom();
        Direction direction = Direction.Type.HORIZONTAL.random(random);
        BlockPos start = anchor;
        boolean changed = false;
        for (int step = 0; step < 6; step++) {
            BlockPos column = start.offset(direction, step);
            for (int y = 0; y < 3; y++) {
                BlockPos target = column.up(y);
                if (Herobrine.claimService().isProtected(world, target, actor)) {
                    Herobrine.telemetry().recordClaimBlock("manifestation");
                    continue;
                }
                BlockState state = world.getBlockState(target);
                if (!state.isAir()) {
                    world.setBlockState(target, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                    changed = true;
                }
            }
            BlockPos floor = column.down();
            if (!Herobrine.claimService().isProtected(world, floor, actor)) {
                BlockState floorState = world.getBlockState(floor);
                if (floorState.isAir()) {
                    world.setBlockState(floor, Blocks.SMOOTH_STONE.getDefaultState(), Block.NOTIFY_ALL);
                    changed = true;
                }
            } else {
                Herobrine.telemetry().recordClaimBlock("manifestation");
            }
            if (step % 2 == 0) {
                BlockPos torchPos = column.up().offset(direction.rotateYClockwise());
                if (Herobrine.claimService().isProtected(world, torchPos, actor)) {
                    Herobrine.telemetry().recordClaimBlock("manifestation");
                    continue;
                }
                if (world.getBlockState(torchPos).isAir()) {
                    world.setBlockState(torchPos, Blocks.REDSTONE_TORCH.getDefaultState(), Block.NOTIFY_ALL);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static boolean disruptMining(ServerWorld world, BlockPos anchor, UUID actor, ServerPlayerEntity player) {
        if (player == null) {
            return false;
        }
        Vec3d look = player.getRotationVec(1.0f).normalize();
        BlockPos target = BlockPos.ofFloored(player.getX() + look.x * 1.7, player.getBodyY(0.2), player.getZ() + look.z * 1.7);
        if (world.isAir(target)) {
            return false;
        }
        if (Herobrine.claimService().isProtected(world, target, actor)) {
            Herobrine.telemetry().recordClaimBlock("manifestation");
            return false;
        }
        BlockState previous = world.getBlockState(target);
        world.setBlockState(target, Blocks.NETHERRACK.getDefaultState(), Block.NOTIFY_ALL);
        spawnBlockParticles(world, target, previous);
        world.playSound(null, target, SoundEvents.BLOCK_NETHERRACK_PLACE, SoundCategory.BLOCKS, 0.6f, 0.8f);
        return true;
    }

    private static boolean jamWorkbench(ServerWorld world, BlockPos anchor, UUID actor) {
        BlockPos table = findNearestBlock(world, anchor, 4, state -> state.isOf(Blocks.CRAFTING_TABLE));
        if (table == null) {
            return false;
        }
        if (Herobrine.claimService().isProtected(world, table, actor)) {
            Herobrine.telemetry().recordClaimBlock("manifestation");
            return false;
        }
        BlockPos above = table.up();
        if (world.isAir(above)) {
            world.setBlockState(above, Blocks.CANDLE.getDefaultState(), Block.NOTIFY_ALL);
        }
        world.playSound(null, table, SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE, SoundCategory.BLOCKS, 0.8f, 0.5f);
        spawnParticles(world, ParticleTypes.SMOKE, table, 10, 0.2);
        return true;
    }

    private static boolean knockWindow(ServerWorld world, BlockPos anchor, UUID actor) {
        BlockPos window = findNearestBlock(world, anchor, 5, state -> state.isOf(Blocks.GLASS) || state.isOf(Blocks.GLASS_PANE));
        if (window == null) {
            return false;
        }
        world.playSound(null, window, SoundEvents.BLOCK_GLASS_HIT, SoundCategory.BLOCKS, 0.7f, 0.7f);
        spawnParticles(world, ParticleTypes.CRIT, window, 8, 0.1);
        return true;
    }

    private static BlockPos findNearestBlock(ServerWorld world, BlockPos origin, int radius, java.util.function.Predicate<BlockState> predicate) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(origin.add(-radius, -2, -radius), origin.add(radius, 2, radius))) {
            BlockState state = world.getBlockState(pos);
            if (!predicate.test(state)) {
                continue;
            }
            double dist = pos.getSquaredDistance(origin);
            if (dist < bestDistance) {
                bestDistance = dist;
                best = pos.toImmutable();
            }
        }
        return best;
    }

    private static boolean chestMischief(ServerWorld world, BlockPos anchor, UUID actor) {
        for (BlockPos pos : BlockPos.iterate(anchor.add(-5, -1, -5), anchor.add(5, 1, 5))) {
            BlockEntity entity = world.getBlockEntity(pos);
            if (!(entity instanceof ChestBlockEntity chest)) {
                continue;
            }
            if (Herobrine.claimService().isProtected(world, pos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                continue;
            }
            Inventory inventory = chest;
            if (inventory.isEmpty() || inventory.size() < 2) {
                continue;
            }
            net.minecraft.util.math.random.Random random = world.getRandom();
            int a = random.nextInt(inventory.size());
            int b = random.nextInt(inventory.size());
            ItemStack stackA = inventory.getStack(a).copy();
            inventory.setStack(a, inventory.getStack(b));
            inventory.setStack(b, stackA);
            world.playSound(null, pos, SoundEvents.BLOCK_CHEST_CLOSE, SoundCategory.BLOCKS, 0.7f, 0.9f);
            chest.markDirty();
            return true;
        }
        return false;
    }

    private static boolean corruptVillage(ServerWorld world, BlockPos anchor, UUID actor) {
        List<VillagerEntity> villagers = world.getEntitiesByClass(VillagerEntity.class,
                Box.of(Vec3d.ofCenter(anchor), 64.0, 32.0, 64.0), villager -> true);
        if (villagers.isEmpty()) {
            return false;
        }
        VillagerEntity focusVillager = villagers.get(world.getRandom().nextInt(villagers.size()));
        BlockPos focus = focusVillager.getBlockPos();
        boolean changed = false;
        for (BlockPos pos : BlockPos.iterate(focus.add(-4, -1, -4), focus.add(4, 3, 4))) {
            if (Herobrine.claimService().isProtected(world, pos, actor)) {
                Herobrine.telemetry().recordClaimBlock("manifestation");
                continue;
            }
            BlockState state = world.getBlockState(pos);
            if (state.isIn(BlockTags.PLANKS)) {
                world.setBlockState(pos, Blocks.NETHER_BRICKS.getDefaultState(), Block.NOTIFY_ALL);
                changed = true;
            } else if (state.isIn(BlockTags.LEAVES)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                changed = true;
            }
        }
        if (changed) {
            world.playSound(null, focus, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 0.6f, 0.5f);
        }
        return changed;
    }

    private static boolean summonFog(ServerWorld world, BlockPos anchor, ServerPlayerEntity player) {
        spawnParticles(world, ParticleTypes.CLOUD, anchor, 40, 1.0);
        spawnParticles(world, ParticleTypes.ASH, anchor, 24, 0.6);
        if (player != null) {
            applyEffect(player, new StatusEffectInstance(StatusEffects.BLINDNESS, 80, 0));
            applyEffect(player, new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0));
        }
        playSound(world, anchor, SoundEvents.AMBIENT_CAVE.value(), 0.7f);
        return true;
    }

    private static boolean totemPulse(ServerWorld world, BlockPos anchor) {
        spawnParticles(world, ParticleTypes.TOTEM_OF_UNDYING, anchor, 30, 0.5);
        return playSound(world, anchor, SoundEvents.ITEM_TOTEM_USE, 1.0f);
    }

    private static boolean voidGrasp(ServerWorld world, BlockPos anchor, ServerPlayerEntity player) {
        spawnParticles(world, ParticleTypes.END_ROD, anchor, 24, 0.3);
        applyEffect(player, new StatusEffectInstance(StatusEffects.LEVITATION, 60, 0));
        return true;
    }

    private static boolean wardenWarning(ServerWorld world, BlockPos anchor, ServerPlayerEntity player) {
        spawnParticles(world, ParticleTypes.SONIC_BOOM, anchor, 6, 0.2);
        applyEffect(player, new StatusEffectInstance(StatusEffects.DARKNESS, 120, 0));
        playSound(world, anchor, SoundEvents.ENTITY_WARDEN_NEARBY_CLOSE, 1.0f);
        return true;
    }

    private static boolean forceWeather(ServerWorld world, boolean rain, boolean thunder) {
        world.setWeather(0, 200, rain, thunder);
        return true;
    }

    private static boolean guardianCurse(ServerWorld world, BlockPos anchor, ServerPlayerEntity player) {
        playSound(world, anchor, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 1.0f);
        applyEffect(player, new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 200, 1));
        return true;
    }

    private static boolean sendHint(EncounterDefinition definition, EncounterContext context) {
        Text hint = Text.literal("[Echoes] ").append(Text.literal(definition.description()).formatted(Formatting.GRAY));
        if (context.hasPlayer()) {
            context.player().sendMessage(hint, false);
        }
        context.source().sendFeedback(() -> hint, false);
        return true;
    }

    private static boolean strikeLightning(ServerWorld world, BlockPos anchor) {
        LightningEntity lightning = new LightningEntity(EntityType.LIGHTNING_BOLT, world);
        lightning.refreshPositionAfterTeleport(anchor.getX() + 0.5, anchor.getY() + 1, anchor.getZ() + 0.5);
        return world.spawnEntity(lightning);
    }

    private static boolean findAndAct(ServerWorld world, BlockPos anchor, int radius, Predicate<BlockState> predicate, Function<BlockPos, Boolean> action) {
        for (BlockPos pos : BlockPos.iterate(anchor.add(-radius, -2, -radius), anchor.add(radius, 2, radius))) {
            BlockPos immutable = pos.toImmutable();
            if (!predicate.test(world.getBlockState(immutable))) {
                continue;
            }
            if (action.apply(immutable)) {
                return true;
            }
        }
        return false;
    }

    private static void spawnBlockParticles(ServerWorld world, BlockPos pos, BlockState state) {
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.1, 0.3, 0.02);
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
