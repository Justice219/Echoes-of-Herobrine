package org.justice2x.herobrine.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.EncounterDirector;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

/**
 * Stores tunable options that can be edited live by operators.
 */
public final class EchoesConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "echoes-of-herobrine.json";

    private double globalIntensity = 1.0;
    private boolean shrineEnabled = true;
    private boolean corruptionDestructive = true;
    private double corruptionTimelineDays = 14.0;
    private final Map<String, Boolean> moduleToggles = new java.util.HashMap<>();
    private final java.util.List<String> webhookEndpoints = new java.util.ArrayList<>();

    public double globalIntensity() {
        return globalIntensity;
    }

    public void setGlobalIntensity(double globalIntensity) {
        this.globalIntensity = Math.max(0.1, Math.min(2.5, globalIntensity));
    }

    public boolean shrineEnabled() {
        return shrineEnabled;
    }

    public void setShrineEnabled(boolean shrineEnabled) {
        this.shrineEnabled = shrineEnabled;
    }

    public boolean corruptionDestructive() {
        return corruptionDestructive;
    }

    public void setCorruptionDestructive(boolean corruptionDestructive) {
        this.corruptionDestructive = corruptionDestructive;
    }

    public double corruptionTimelineDays() {
        return corruptionTimelineDays;
    }

    public void setCorruptionTimelineDays(double corruptionTimelineDays) {
        double clamped = Math.max(4.0, Math.min(28.0, corruptionTimelineDays));
        this.corruptionTimelineDays = clamped;
    }

    public Map<String, Boolean> moduleToggles() {
        return moduleToggles;
    }

    public boolean isModuleEnabled(String id) {
        return moduleToggles.getOrDefault(id, true);
    }

    public java.util.List<String> webhookEndpoints() {
        return webhookEndpoints;
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    public static EchoesConfig load() {
        Path path = configPath();
        if (Files.notExists(path)) {
            return new EchoesConfig();
        }
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            EchoesConfig config = GSON.fromJson(reader, EchoesConfig.class);
            return config != null ? config : new EchoesConfig();
        } catch (IOException ex) {
            Herobrine.LOGGER.error("[Echoes] Failed to read config {}: {}", path, ex.getMessage());
            return new EchoesConfig();
        }
    }

    public void save() {
        Path path = configPath();
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            GSON.toJson(this, writer);
        } catch (IOException ex) {
            Herobrine.LOGGER.error("[Echoes] Failed to save config {}: {}", path, ex.getMessage());
        }
    }

    public void syncWithDirector(EncounterDirector director) {
        moduleToggles.keySet().retainAll(director.moduleIds().stream().map(Identifier::toString).toList());
    }
}
