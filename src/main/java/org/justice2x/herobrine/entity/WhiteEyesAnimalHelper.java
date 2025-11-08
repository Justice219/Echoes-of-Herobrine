package org.justice2x.herobrine.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.random.Random;

/**
 * Utility for spawning possessed livestock variants.
 */
public final class WhiteEyesAnimalHelper {

    private static final EntityType<? extends AnimalEntity>[] TYPES = new EntityType[]{
            HerobrineEntities.POSSESSED_SHEEP,
            HerobrineEntities.POSSESSED_COW,
            HerobrineEntities.POSSESSED_PIG
    };

    private WhiteEyesAnimalHelper() {
    }

    public static void spawn(ServerWorld world, BlockPos anchor, int count) {
        Random random = world.getRandom();
        for (int i = 0; i < count; i++) {
            EntityType<? extends AnimalEntity> type = TYPES[random.nextInt(TYPES.length)];
            AnimalEntity entity = type.create(world, SpawnReason.EVENT);
            if (entity == null) {
                continue;
            }
            BlockPos spawn = findGround(world, anchor.add(random.nextBetween(-4, 4), 0, random.nextBetween(-4, 4)));
            entity.refreshPositionAndAngles(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, random.nextFloat() * 360f, 0);
            configure(entity);
            world.spawnEntity(entity);
        }
    }

    private static BlockPos findGround(ServerWorld world, BlockPos pos) {
        Mutable mutable = pos.mutableCopy();
        while (mutable.getY() > world.getBottomY() && world.getBlockState(mutable).isAir()) {
            mutable.move(0, -1, 0);
        }
        return mutable.up();
    }

    private static void configure(AnimalEntity entity) {
        entity.setPersistent();
        entity.setCustomName(Text.literal("White-Eyed " + entity.getType().getName().getString()).formatted(Formatting.WHITE));
        entity.setCustomNameVisible(false);
        entity.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 20 * 60, 0, false, false));
    }
}
