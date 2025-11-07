package org.justice2x.herobrine.structure;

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

public final class EchoStructureReloadListener implements SimpleSynchronousResourceReloadListener {

    private static final Gson GSON = new GsonBuilder().setLenient().create();
    private final EchoStructureManager manager;

    public EchoStructureReloadListener(EchoStructureManager manager) {
        this.manager = manager;
    }

    @Override
    public Identifier getFabricId() {
        return Identifier.of(Herobrine.MOD_ID, "echo_structures");
    }

    @Override
    public void reload(ResourceManager manager) {
        Map<Identifier, EchoStructureDefinition> loaded = new HashMap<>();
        manager.findResources("echoes/structures", id -> id.getPath().endsWith(".json"))
                .forEach((identifier, resource) -> {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                        JsonObject json = GSON.fromJson(reader, JsonObject.class);
                        EchoStructureDefinition definition = EchoStructureDefinition.fromJson(identifier, json);
                        loaded.put(identifier, definition);
                    } catch (IOException e) {
                        Herobrine.LOGGER.error("[Echoes] Failed to read echo structure {}: {}", identifier, e.getMessage());
                    } catch (Exception e) {
                        Herobrine.LOGGER.error("[Echoes] Failed to parse echo structure {}: {}", identifier, e.getMessage());
                    }
                });
        this.manager.reload(loaded);
    }
}
