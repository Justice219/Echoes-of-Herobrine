package org.justice2x.herobrine.ritual;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Hot-reloads ritual definitions from datapacks (data/&lt;namespace&gt;/echoes/rituals/*.json).
 */
public final class RitualDefinitionReloadListener implements SimpleSynchronousResourceReloadListener {

    private static final Gson GSON = new GsonBuilder().setLenient().create();
    private final RitualManager manager;

    public RitualDefinitionReloadListener(RitualManager manager) {
        this.manager = manager;
    }

    @Override
    public Identifier getFabricId() {
        return Identifier.of(Herobrine.MOD_ID, "ritual_definitions");
    }

    @Override
    public void reload(ResourceManager manager) {
        Map<Identifier, RitualDefinition> loaded = new HashMap<>();
        manager.findResources("echoes/rituals", id -> id.getPath().endsWith(".json"))
                .forEach((identifier, resource) -> {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                        JsonObject json = GSON.fromJson(reader, JsonObject.class);
                        String path = identifier.getPath();
                        if (path.endsWith(".json")) {
                            path = path.substring(0, path.length() - 5);
                        }
                        Identifier cleanId = Identifier.of(identifier.getNamespace(), path);
                        RitualDefinition definition = RitualDefinition.fromJson(cleanId, json);
                        loaded.put(cleanId, definition);
                    } catch (IOException e) {
                        Herobrine.LOGGER.error("[Echoes] Failed to read ritual definition {}: {}", identifier, e.getMessage());
                    } catch (Exception e) {
                        Herobrine.LOGGER.error("[Echoes] Failed to parse ritual definition {}: {}", identifier, e.getMessage());
                    }
                });
        this.manager.reload(loaded);
    }
}
