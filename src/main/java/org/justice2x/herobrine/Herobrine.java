package org.justice2x.herobrine;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resource.ResourceType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.justice2x.herobrine.command.EchoesCommand;
import org.justice2x.herobrine.config.ConfigService;
import org.justice2x.herobrine.encounter.EncounterDefinitionReloadListener;
import org.justice2x.herobrine.encounter.EncounterDirector;
import org.justice2x.herobrine.migration.FogMigrationService;
import org.justice2x.herobrine.ritual.ShrineRituals;
import org.justice2x.herobrine.suspicion.SuspicionTracker;
import org.justice2x.herobrine.testing.TestScenarioRegistry;

public class Herobrine implements ModInitializer {

    public static final String MOD_ID = "herobrine";
    public static final Logger LOGGER = LogManager.getLogger("Echoes of Herobrine");

    private static final SuspicionTracker SUSPICION_TRACKER = new SuspicionTracker();
    private static final EncounterDirector ENCOUNTER_DIRECTOR = new EncounterDirector();
    private static final ConfigService CONFIG_SERVICE = new ConfigService(ENCOUNTER_DIRECTOR);
    private static final FogMigrationService FOG_MIGRATION_SERVICE = new FogMigrationService(ENCOUNTER_DIRECTOR);

    static {
        ENCOUNTER_DIRECTOR.attachConfigService(CONFIG_SERVICE);
    }

    @Override
    public void onInitialize() {
        EchoesCommand.bootstrap();
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new EncounterDefinitionReloadListener(ENCOUNTER_DIRECTOR, CONFIG_SERVICE));
        TestScenarioRegistry.bootstrap();
        ShrineRituals.register();

        ServerTickEvents.START_SERVER_TICK.register(server -> {
            long time = server.getOverworld().getTime();
            SUSPICION_TRACKER.tick(time);
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SUSPICION_TRACKER.purge());
    }

    public static SuspicionTracker suspicionTracker() {
        return SUSPICION_TRACKER;
    }

    public static EncounterDirector encounterDirector() {
        return ENCOUNTER_DIRECTOR;
    }

    public static FogMigrationService fogMigrationService() {
        return FOG_MIGRATION_SERVICE;
    }

    public static ConfigService configService() {
        return CONFIG_SERVICE;
    }
}
