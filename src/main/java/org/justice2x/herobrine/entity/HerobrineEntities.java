package org.justice2x.herobrine.entity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.entity.PossessedSheepEntity;
import org.justice2x.herobrine.entity.PossessedCowEntity;
import org.justice2x.herobrine.entity.PossessedPigEntity;

/**
 * Holds custom entity registrations for Echoes of Herobrine.
 */
public final class HerobrineEntities {

    private static final Identifier APPARITION_ID = Identifier.of(Herobrine.MOD_ID, "apparition");
    private static final RegistryKey<EntityType<?>> APPARITION_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, APPARITION_ID);

    public static final EntityType<HerobrineApparitionEntity> HEROBRINE_APPARITION =
            Registry.register(
                    Registries.ENTITY_TYPE,
                    APPARITION_ID,
                    FabricEntityTypeBuilder.<HerobrineApparitionEntity>create(SpawnGroup.MONSTER, HerobrineApparitionEntity::new)
                            .dimensions(EntityDimensions.fixed(0.6f, 1.95f))
                            .trackRangeChunks(8)
                            .forceTrackedVelocityUpdates(false)
                            .build(APPARITION_KEY)
            );

    private static final Identifier POSSESSED_SHEEP_ID = Identifier.of(Herobrine.MOD_ID, "possessed_sheep");
    private static final RegistryKey<EntityType<?>> POSSESSED_SHEEP_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, POSSESSED_SHEEP_ID);
    private static final Identifier POSSESSED_COW_ID = Identifier.of(Herobrine.MOD_ID, "possessed_cow");
    private static final RegistryKey<EntityType<?>> POSSESSED_COW_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, POSSESSED_COW_ID);
    private static final Identifier POSSESSED_PIG_ID = Identifier.of(Herobrine.MOD_ID, "possessed_pig");
    private static final RegistryKey<EntityType<?>> POSSESSED_PIG_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, POSSESSED_PIG_ID);

    public static final EntityType<PossessedSheepEntity> POSSESSED_SHEEP =
            Registry.register(
                    Registries.ENTITY_TYPE,
                    POSSESSED_SHEEP_ID,
                    FabricEntityTypeBuilder.<PossessedSheepEntity>create(SpawnGroup.MONSTER, PossessedSheepEntity::new)
                            .dimensions(EntityDimensions.fixed(0.9f, 1.3f))
                            .trackRangeChunks(8)
                            .build(POSSESSED_SHEEP_KEY)
            );

    public static final EntityType<PossessedCowEntity> POSSESSED_COW =
            Registry.register(
                    Registries.ENTITY_TYPE,
                    POSSESSED_COW_ID,
                    FabricEntityTypeBuilder.<PossessedCowEntity>create(SpawnGroup.MONSTER, PossessedCowEntity::new)
                            .dimensions(EntityDimensions.fixed(0.9f, 1.4f))
                            .trackRangeChunks(8)
                            .build(POSSESSED_COW_KEY)
            );

    public static final EntityType<PossessedPigEntity> POSSESSED_PIG =
            Registry.register(
                    Registries.ENTITY_TYPE,
                    POSSESSED_PIG_ID,
                    FabricEntityTypeBuilder.<PossessedPigEntity>create(SpawnGroup.MONSTER, PossessedPigEntity::new)
                            .dimensions(EntityDimensions.fixed(0.9f, 0.9f))
                            .trackRangeChunks(8)
                            .build(POSSESSED_PIG_KEY)
            );

    private HerobrineEntities() {
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(HEROBRINE_APPARITION, HerobrineApparitionEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(POSSESSED_SHEEP, PossessedSheepEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(POSSESSED_COW, PossessedCowEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(POSSESSED_PIG, PossessedPigEntity.createAttributes());
    }
}
