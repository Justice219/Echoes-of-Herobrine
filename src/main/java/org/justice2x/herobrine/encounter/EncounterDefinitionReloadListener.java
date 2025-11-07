package org.justice2x.herobrine.encounter;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.config.ConfigService;
import org.justice2x.herobrine.testing.TestScenarioRegistry;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads encounter definitions from datapacks located under data/&lt;namespace&gt;/echoes/encounters.
 */
public final class EncounterDefinitionReloadListener implements SimpleSynchronousResourceReloadListener {

    private static final Gson GSON = new GsonBuilder().setLenient().create();
    private final EncounterDirector director;
    private final ConfigService configService;

    public EncounterDefinitionReloadListener(EncounterDirector director, ConfigService configService) {
        this.director = director;
        this.configService = configService;
    }

    @Override
    public Identifier getFabricId() {
        return Identifier.of(Herobrine.MOD_ID, "encounter_definitions");
    }

    @Override
    public void reload(ResourceManager manager) {
        Map<Identifier, EncounterDefinition> loaded = new HashMap<>();
        manager.findResources("echoes/encounters", identifier -> identifier.getPath().endsWith(".json"))
                .forEach((identifier, resource) -> {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                        JsonObject json = GSON.fromJson(reader, JsonObject.class);
                        EncounterDefinition definition = EncounterDefinition.fromJson(identifier, json);
                        loaded.put(identifier, definition);
                    } catch (IOException e) {
                        Herobrine.LOGGER.error("[Echoes] Failed to read encounter definition {}: {}", identifier, e.getMessage());
                    } catch (Exception e) {
                        Herobrine.LOGGER.error("[Echoes] Failed to parse encounter definition {}: {}", identifier, e.getMessage());
                    }
                });
        director.reload(loaded);
        TestScenarioRegistry.syncEncounterScenarios(director.moduleIds());
        configService.onDefinitionsReloaded();
    }
}
