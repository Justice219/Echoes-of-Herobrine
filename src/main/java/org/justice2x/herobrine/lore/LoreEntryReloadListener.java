package org.justice2x.herobrine.lore;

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

public final class LoreEntryReloadListener implements SimpleSynchronousResourceReloadListener {

    private static final Gson GSON = new GsonBuilder().setLenient().create();
    private final LoreRegistry registry;

    public LoreEntryReloadListener(LoreRegistry registry) {
        this.registry = registry;
    }

    @Override
    public Identifier getFabricId() {
        return Identifier.of(Herobrine.MOD_ID, "lore_entries");
    }

    @Override
    public void reload(ResourceManager manager) {
        Map<Identifier, LoreEntry> loaded = new HashMap<>();
        manager.findResources("echoes/lore", id -> id.getPath().endsWith(".json"))
                .forEach((identifier, resource) -> {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                        JsonObject json = GSON.fromJson(reader, JsonObject.class);
                        LoreEntry entry = LoreEntry.fromJson(identifier, json);
                        loaded.put(identifier, entry);
                    } catch (IOException e) {
                        Herobrine.LOGGER.error("[Echoes] Failed to read lore entry {}: {}", identifier, e.getMessage());
                    } catch (Exception e) {
                        Herobrine.LOGGER.error("[Echoes] Failed to parse lore entry {}: {}", identifier, e.getMessage());
                    }
                });
        registry.reload(loaded);
    }
}
