package org.justice2x.herobrine.audit;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;
import org.justice2x.herobrine.Herobrine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.List;

/**
 * Persists admin command activity so operators can reconstruct session history (PRD §Multiplayer & Server Support).
 */
public final class AuditLogService {

    private static final int MAX_RECENT = 64;
    private static final Gson GSON = new Gson();

    private final ArrayDeque<AuditEntry> recent = new ArrayDeque<>(MAX_RECENT);
    private Path logFile;

    public synchronized void attach(MinecraftServer server) {
        Path root = server.getSavePath(WorldSavePath.ROOT).resolve("echoes");
        try {
            Files.createDirectories(root);
        } catch (IOException ex) {
            Herobrine.LOGGER.error("[Echoes] Failed to prepare audit log directory {}: {}", root, ex.getMessage());
            return;
        }
        logFile = root.resolve("audit.log");
        hydrateRecent();
    }

    public synchronized void detach() {
        recent.clear();
        logFile = null;
    }

    public synchronized void record(String actor, String action) {
        AuditEntry entry = new AuditEntry(System.currentTimeMillis(), actor, action);
        recent.addFirst(entry);
        while (recent.size() > MAX_RECENT) {
            recent.removeLast();
        }
        flush(entry);
    }

    public synchronized List<AuditEntry> recent(int limit) {
        return recent.stream().limit(limit).toList();
    }

    private void hydrateRecent() {
        recent.clear();
        if (logFile == null || Files.notExists(logFile)) {
            return;
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(logFile, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            Herobrine.LOGGER.warn("[Echoes] Failed to read audit log {}: {}", logFile, ex.getMessage());
            return;
        }
        int start = Math.max(0, lines.size() - MAX_RECENT);
        for (int i = start; i < lines.size(); i++) {
            AuditEntry entry = deserialize(lines.get(i));
            if (entry != null) {
                recent.addFirst(entry);
            }
        }
    }

    private void flush(AuditEntry entry) {
        if (logFile == null) {
            return;
        }
        String line = serialize(entry) + System.lineSeparator();
        try {
            Files.writeString(logFile, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ex) {
            Herobrine.LOGGER.warn("[Echoes] Failed to append audit log entry: {}", ex.getMessage());
        }
    }

    private static String serialize(AuditEntry entry) {
        return GSON.toJson(entry);
    }

    private static AuditEntry deserialize(String raw) {
        try {
            return GSON.fromJson(raw, AuditEntry.class);
        } catch (JsonSyntaxException ex) {
            Herobrine.LOGGER.warn("[Echoes] Skipping malformed audit log entry '{}': {}", raw, ex.getMessage());
            return null;
        }
    }

    public record AuditEntry(long timestamp, String actor, String action) {
    }
}
