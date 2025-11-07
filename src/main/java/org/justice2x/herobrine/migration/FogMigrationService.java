package org.justice2x.herobrine.migration;

import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.EncounterDirector;

import java.util.Optional;

/**
 * Coordinates migration of legacy configs and exposes summaries to commands/UI.
 */
public final class FogMigrationService {

    private final FogConfigMigrator migrator = new FogConfigMigrator();
    private final EncounterDirector director;
    private FogProfile activeProfile;
    private MigrationResult lastResult;

    public FogMigrationService(EncounterDirector director) {
        this.director = director;
    }

    public MigrationResult preview() {
        lastResult = migrator.migrate();
        return lastResult;
    }

    public MigrationResult apply() {
        lastResult = migrator.migrate();
        if (lastResult.success() && lastResult.profileOptional().isPresent()) {
            activeProfile = lastResult.profileOptional().get();
            director.applyLegacyPersonaWeights(activeProfile.personaWeights());
            Herobrine.LOGGER.info("[Echoes] Applied legacy persona weights and suspicion multiplier.");
            Herobrine.loreRegistry().unlockGlobal(Identifier.of(Herobrine.MOD_ID, "echoes/lore/from_the_fog"));
        }
        return lastResult;
    }

    public Optional<FogProfile> activeProfile() {
        return Optional.ofNullable(activeProfile);
    }

    public Optional<MigrationResult> lastResult() {
        return Optional.ofNullable(lastResult);
    }
}
