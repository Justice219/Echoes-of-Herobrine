package org.justice2x.herobrine;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resource.ResourceType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.justice2x.herobrine.audit.AuditLogService;
import org.justice2x.herobrine.command.EchoesCommand;
import org.justice2x.herobrine.compat.claim.ClaimIntegrationService;
import org.justice2x.herobrine.config.ConfigService;
import org.justice2x.herobrine.encounter.AggressionScheduler;
import org.justice2x.herobrine.encounter.EncounterDefinitionReloadListener;
import org.justice2x.herobrine.encounter.EncounterDirector;
import org.justice2x.herobrine.entity.HerobrineEntities;
import org.justice2x.herobrine.lore.LoreEntryReloadListener;
import org.justice2x.herobrine.lore.LoreRegistry;
import org.justice2x.herobrine.debug.DebugHudService;
import org.justice2x.herobrine.migration.FogMigrationService;
import org.justice2x.herobrine.net.ConfigMenuSyncPayload;
import org.justice2x.herobrine.net.ConfigUpdatePayload;
import org.justice2x.herobrine.net.LoreSyncPayload;
import org.justice2x.herobrine.net.PlayerSettingsSyncPayload;
import org.justice2x.herobrine.net.PlayerSettingsUpdatePayload;
import org.justice2x.herobrine.net.TestMenuRunPayload;
import org.justice2x.herobrine.net.TestMenuSyncPayload;
import org.justice2x.herobrine.net.WebhookBroadcaster;
import org.justice2x.herobrine.net.DebugHudPayload;
import org.justice2x.herobrine.player.PlayerSettingsService;
import org.justice2x.herobrine.ritual.RitualDefinitionReloadListener;
import org.justice2x.herobrine.ritual.RitualManager;
import org.justice2x.herobrine.ritual.ShrineRituals;
import org.justice2x.herobrine.suspicion.SuspicionTracker;
import org.justice2x.herobrine.structure.EchoStructureManager;
import org.justice2x.herobrine.structure.EchoStructureReloadListener;
import org.justice2x.herobrine.telemetry.PerformanceTelemetry;
import org.justice2x.herobrine.testing.TestScenarioRegistry;

import java.util.List;

public class Herobrine implements ModInitializer {

    public static final String MOD_ID = "herobrine";
    public static final Logger LOGGER = LogManager.getLogger("Echoes of Herobrine");

    private static final SuspicionTracker SUSPICION_TRACKER = new SuspicionTracker();
    private static final EncounterDirector ENCOUNTER_DIRECTOR = new EncounterDirector();
    private static final ConfigService CONFIG_SERVICE = new ConfigService(ENCOUNTER_DIRECTOR);
    private static final FogMigrationService FOG_MIGRATION_SERVICE = new FogMigrationService(ENCOUNTER_DIRECTOR);
    private static final RitualManager RITUAL_MANAGER = new RitualManager();
    private static final EchoStructureManager STRUCTURE_MANAGER = new EchoStructureManager();
    private static final LoreRegistry LORE_REGISTRY = new LoreRegistry();
    private static final AuditLogService AUDIT_LOG = new AuditLogService();
    private static final ClaimIntegrationService CLAIM_SERVICE = new ClaimIntegrationService();
    private static final PerformanceTelemetry TELEMETRY = new PerformanceTelemetry();
    private static final PlayerSettingsService PLAYER_SETTINGS = new PlayerSettingsService();
    private static final AggressionScheduler AGGRESSION = new AggressionScheduler();
    private static final DebugHudService DEBUG_HUD = new DebugHudService();

    static {
        ENCOUNTER_DIRECTOR.attachConfigService(CONFIG_SERVICE);
    }

    @Override
    public void onInitialize() {
        EchoesCommand.bootstrap();
        HerobrineEntities.init();
        PayloadTypeRegistry.playS2C().register(LoreSyncPayload.ID, LoreSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PlayerSettingsSyncPayload.ID, PlayerSettingsSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ConfigMenuSyncPayload.ID, ConfigMenuSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(TestMenuSyncPayload.ID, TestMenuSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DebugHudPayload.ID, DebugHudPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PlayerSettingsUpdatePayload.ID, PlayerSettingsUpdatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ConfigUpdatePayload.ID, ConfigUpdatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(TestMenuRunPayload.ID, TestMenuRunPayload.CODEC);
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new EncounterDefinitionReloadListener(ENCOUNTER_DIRECTOR, CONFIG_SERVICE));
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new RitualDefinitionReloadListener(RITUAL_MANAGER));
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new EchoStructureReloadListener(STRUCTURE_MANAGER));
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new LoreEntryReloadListener(LORE_REGISTRY));
        TestScenarioRegistry.bootstrap();
        ShrineRituals.register();
        WebhookBroadcaster.init();
        ServerPlayNetworking.registerGlobalReceiver(PlayerSettingsUpdatePayload.ID, (payload, context) -> {
            var player = context.player();
            context.server().execute(() -> PLAYER_SETTINGS.handleClientUpdate(player, payload));
        });
        ServerPlayNetworking.registerGlobalReceiver(ConfigUpdatePayload.ID, (payload, context) -> {
            var player = context.player();
            context.server().execute(() -> handleConfigUpdate(player, payload));
        });
        ServerPlayNetworking.registerGlobalReceiver(TestMenuRunPayload.ID, (payload, context) -> {
            var player = context.player();
            context.server().execute(() -> handleTestRun(player, payload));
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> PLAYER_SETTINGS.sync(handler.getPlayer(), false)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                server.execute(() -> DEBUG_HUD.remove(handler.getPlayer().getUuid())));

        ServerTickEvents.START_SERVER_TICK.register(server -> {
            long time = server.getOverworld().getTime();
            SUSPICION_TRACKER.tick(time);
            AGGRESSION.tick(server);
            DEBUG_HUD.tick(server, time);
        });
        ServerTickEvents.END_SERVER_TICK.register(STRUCTURE_MANAGER::tick);

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            AUDIT_LOG.attach(server);
            PLAYER_SETTINGS.attach(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SUSPICION_TRACKER.purge();
            AUDIT_LOG.detach();
            PLAYER_SETTINGS.detach();
            DEBUG_HUD.clear();
        });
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

    public static RitualManager ritualManager() {
        return RITUAL_MANAGER;
    }

    public static EchoStructureManager structureManager() {
        return STRUCTURE_MANAGER;
    }

    public static LoreRegistry loreRegistry() {
        return LORE_REGISTRY;
    }

    public static AuditLogService auditLog() {
        return AUDIT_LOG;
    }

    public static ClaimIntegrationService claimService() {
        return CLAIM_SERVICE;
    }

    public static PerformanceTelemetry telemetry() {
        return TELEMETRY;
    }

    public static PlayerSettingsService playerSettings() {
        return PLAYER_SETTINGS;
    }

    public static DebugHudService debugHud() {
        return DEBUG_HUD;
    }

    public static void sendConfigMenu(ServerPlayerEntity player, boolean openScreen) {
        var config = CONFIG_SERVICE.config();
        var modules = ENCOUNTER_DIRECTOR.moduleIds().stream()
                .sorted()
                .map(id -> {
                    String display = ENCOUNTER_DIRECTOR.definition(id)
                            .map(def -> def.title().isEmpty() ? id.getPath() : def.title())
                            .orElse(id.getPath());
                    return new ConfigMenuSyncPayload.ModuleEntry(id.toString(), display, CONFIG_SERVICE.isModuleEnabled(id.toString()));
                })
                .toList();
        ConfigMenuSyncPayload payload = new ConfigMenuSyncPayload(config.globalIntensity(), config.shrineEnabled(), modules, openScreen);
        ServerPlayNetworking.send(player, payload);
    }

    private static void handleConfigUpdate(ServerPlayerEntity player, ConfigUpdatePayload payload) {
        switch (payload.action()) {
            case INTENSITY -> {
                double value = Math.max(0.1, Math.min(3.0, payload.intensity()));
                CONFIG_SERVICE.update(cfg -> cfg.setGlobalIntensity(value));
                Text notice = Text.translatable("command.echoes.config.intensity",
                                player.getName().getString(), String.format(java.util.Locale.US, "%.2f", value))
                        .formatted(Formatting.GOLD);
                player.getCommandSource().getServer().getPlayerManager().broadcast(notice, false);
                sendConfigMenu(player, false);
            }
            case SHRINE -> {
                CONFIG_SERVICE.update(cfg -> cfg.setShrineEnabled(payload.boolValue()));
                player.sendMessage(Text.translatable(payload.boolValue()
                                ? "text.echoes.config.shrine_enabled"
                                : "text.echoes.config.shrine_disabled")
                        .formatted(Formatting.GREEN), false);
                sendConfigMenu(player, false);
            }
            case MODULE -> {
                if (payload.moduleId() == null) {
                    return;
                }
                CONFIG_SERVICE.update(cfg -> cfg.moduleToggles().put(payload.moduleId(), payload.boolValue()));
                player.sendMessage(Text.translatable(payload.boolValue()
                                ? "text.echoes.config.module_enabled"
                                : "text.echoes.config.module_disabled", payload.moduleId())
                        .formatted(payload.boolValue() ? Formatting.GREEN : Formatting.YELLOW), false);
                sendConfigMenu(player, false);
            }
        }
    }

    public static void sendTestMenu(ServerPlayerEntity player, boolean openScreen) {
        var ids = TestScenarioRegistry.all().keySet().stream()
                .map(Identifier::toString)
                .sorted()
                .toList();
        ServerPlayNetworking.send(player, new TestMenuSyncPayload(ids, openScreen));
    }

    private static void handleTestRun(ServerPlayerEntity player, TestMenuRunPayload payload) {
        Identifier id = Identifier.tryParse(payload.scenarioId());
        if (id == null) {
            player.sendMessage(Text.translatable("screen.echoes.test.invalid", payload.scenarioId()).formatted(Formatting.RED), false);
            return;
        }
        TestScenarioRegistry.get(id).ifPresentOrElse(scenario -> {
            try {
                scenario.run(player.getCommandSource());
                player.sendMessage(Text.translatable("screen.echoes.test.running", id.toString()).formatted(Formatting.GREEN), false);
            } catch (Exception ex) {
                player.sendMessage(Text.literal(ex.getMessage()).formatted(Formatting.RED), false);
            }
        }, () -> player.sendMessage(Text.translatable("screen.echoes.test.invalid", id.toString()).formatted(Formatting.RED), false));
    }
}
