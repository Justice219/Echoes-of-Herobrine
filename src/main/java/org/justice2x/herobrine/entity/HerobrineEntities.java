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

    private HerobrineEntities() {
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(HEROBRINE_APPARITION, HerobrineApparitionEntity.createAttributes());
    }
}
