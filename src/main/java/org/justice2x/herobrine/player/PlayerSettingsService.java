package org.justice2x.herobrine.player;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.WorldSavePath;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.net.PlayerSettingsSyncPayload;
import org.justice2x.herobrine.net.PlayerSettingsUpdatePayload;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores per-player accessibility tweaks (intensity dial, audio preferences) and synchronizes them to clients.
 */
public final class PlayerSettingsService {

    public static final double MIN_INTENSITY = 0.25;
    public static final double MAX_INTENSITY = 1.5;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Map<UUID, PlayerSettings> entries = new ConcurrentHashMap<>();
    private Path savePath;

    public void attach(MinecraftServer server) {
        Path root = server.getSavePath(WorldSavePath.ROOT).resolve("echoes");
        try {
            Files.createDirectories(root);
        } catch (IOException ex) {
            Herobrine.LOGGER.error("[Echoes] Failed to prepare player settings directory {}: {}", root, ex.getMessage());
        }
        savePath = root.resolve("player-settings.json");
        load();
    }

    public void detach() {
        persist();
        entries.clear();
        savePath = null;
    }

    public PlayerSettings settings(UUID playerId) {
        return entries.computeIfAbsent(playerId, unused -> new PlayerSettings(1.0, false));
    }

    public double personalIntensity(UUID playerId) {
        return settings(playerId).personalIntensity();
    }

    public boolean muteAudio(UUID playerId) {
        return settings(playerId).muteAudio();
    }

    public double applyIntensity(UUID playerId, double delta) {
        double global = Herobrine.configService().config().globalIntensity();
        double personal = settings(playerId).personalIntensity();
        return delta * personal * global;
    }

    public void handleClientUpdate(ServerPlayerEntity player, PlayerSettingsUpdatePayload payload) {
        UUID id = player.getUuid();
        PlayerSettings updated = new PlayerSettings(clamp(payload.personalIntensity()), payload.muteAudio());
        entries.put(id, updated);
        persist();
        double combined = updated.personalIntensity() * Herobrine.configService().config().globalIntensity();
        player.sendMessage(Text.translatable("text.echoes.settings.updated", format(combined)), false);
        sync(player, false);
    }

    public void sync(ServerPlayerEntity player, boolean openScreen) {
        PlayerSettings settings = settings(player.getUuid());
        double globalIntensity = Herobrine.configService().config().globalIntensity();
        PlayerSettingsSyncPayload payload = new PlayerSettingsSyncPayload(
                globalIntensity,
                settings.personalIntensity(),
                settings.muteAudio(),
                openScreen
        );
        ServerPlayNetworking.send(player, payload);
    }

    public void syncAll(MinecraftServer server, boolean openScreen) {
        server.getPlayerManager().getPlayerList().forEach(player -> sync(player, openScreen));
    }

    private void load() {
        if (savePath == null || Files.notExists(savePath)) {
            return;
        }
        try {
            JsonObject root = GSON.fromJson(Files.readString(savePath, StandardCharsets.UTF_8), JsonObject.class);
            entries.clear();
            if (root == null || !root.has("players")) {
                return;
            }
            JsonArray array = root.getAsJsonArray("players");
            for (JsonElement element : array) {
                JsonObject obj = element.getAsJsonObject();
                UUID id = UUID.fromString(obj.get("id").getAsString());
                double intensity = obj.get("intensity").getAsDouble();
                boolean mute = obj.get("muteAudio").getAsBoolean();
                entries.put(id, new PlayerSettings(clamp(intensity), mute));
            }
        } catch (Exception ex) {
            Herobrine.LOGGER.warn("[Echoes] Failed to load player settings {}: {}", savePath, ex.getMessage());
        }
    }

    private void persist() {
        if (savePath == null) {
            return;
        }
        JsonArray array = new JsonArray();
        entries.forEach((uuid, settings) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", uuid.toString());
            entry.addProperty("intensity", clamp(settings.personalIntensity()));
            entry.addProperty("muteAudio", settings.muteAudio());
            array.add(entry);
        });
        JsonObject root = new JsonObject();
        root.add("players", array);
        try {
            Files.writeString(savePath, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            Herobrine.LOGGER.warn("[Echoes] Failed to persist player settings {}: {}", savePath, ex.getMessage());
        }
    }

    private static double clamp(double value) {
        return Math.max(MIN_INTENSITY, Math.min(MAX_INTENSITY, value));
    }

    private static String format(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    public record PlayerSettings(double personalIntensity, boolean muteAudio) {
    }
}
