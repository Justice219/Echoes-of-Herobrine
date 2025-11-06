package org.justice2x.herobrine.encounter;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.config.ConfigService;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central orchestrator that keeps track of registered encounter modules and persona overrides.
 * Actual manifestation logic will plug into this class over time.
 */
public final class EncounterDirector {

    public static final EncounterPersona DEFAULT_PERSONA = EncounterPersona.WATCHER;

    private final Map<Identifier, EncounterDefinition> definitions = new ConcurrentHashMap<>();
    private final Map<UUID, EncounterPersona> personaOverrides = new ConcurrentHashMap<>();
    private final Set<UUID> sandboxPlayers = ConcurrentHashMap.newKeySet();
    private final Map<EncounterPersona, Double> legacyPersonaWeights = new EnumMap<>(EncounterPersona.class);
    private final ArrayDeque<ManifestationRecord> feed = new ArrayDeque<>(64);
    private final ArrayDeque<AuditEntry> auditLog = new ArrayDeque<>(16);
    private long feedSequence = 0L;
    private ConfigService configService;
    private volatile boolean paused;

    public void reload(Map<Identifier, EncounterDefinition> newDefinitions) {
        definitions.clear();
        definitions.putAll(newDefinitions);
        if (definitions.isEmpty()) {
            Herobrine.LOGGER.warn("[Echoes] No encounter definitions found; director will idle until datapack reload.");
        } else {
            Herobrine.LOGGER.info("[Echoes] Loaded {} encounter definition(s).", definitions.size());
        }
    }

    public Set<Identifier> moduleIds() {
        return Collections.unmodifiableSet(definitions.keySet());
    }

    public Optional<EncounterDefinition> definition(Identifier id) {
        return Optional.ofNullable(definitions.get(id));
    }

    public EncounterPersona resolvePersona(UUID playerId) {
        return personaOverrides.getOrDefault(playerId, EncounterPersona.WATCHER);
    }

    public void setPersona(UUID playerId, EncounterPersona persona) {
        personaOverrides.put(playerId, persona);
    }

    public boolean clearPersona(UUID playerId) {
        return personaOverrides.remove(playerId) != null;
    }

    public void setSandbox(UUID playerId, boolean enabled) {
        if (enabled) {
            sandboxPlayers.add(playerId);
        } else {
            sandboxPlayers.remove(playerId);
        }
    }

    public boolean isSandbox(UUID playerId) {
        return sandboxPlayers.contains(playerId);
    }

    /**
     * Entry point for scripted/test-triggered encounters. Returns true if an encounter executed.
     */
    public boolean isPaused() {
        return paused;
    }

    public void pause(String actor) {
        if (paused) {
            return;
        }
        paused = true;
        recordAudit(actor, "pause");
        Herobrine.LOGGER.info("[Echoes] Encounter director paused by {}.", actor);
    }

    public void resume(String actor) {
        if (!paused) {
            return;
        }
        paused = false;
        recordAudit(actor, "resume");
        Herobrine.LOGGER.info("[Echoes] Encounter director resumed by {}.", actor);
    }

    public boolean trigger(Identifier id, EncounterContext context) {
        EncounterDefinition definition = definitions.get(id);
        if (definition == null) {
            return false;
        }
        if (paused) {
            context.source().sendFeedback(() ->
                            Text.literal("[Echoes] Director paused; ignoring trigger '" + id + "'.").formatted(Formatting.YELLOW),
                    false);
            return false;
        }
        if (configService != null && !configService.isModuleEnabled(id.toString())) {
            context.source().sendFeedback(() ->
                            Text.literal("[Echoes] Module '" + id + "' disabled in config.").formatted(Formatting.YELLOW),
                    false);
            return false;
        }
        ServerCommandSource source = context.source();
        String message = "[Echoes] Triggered '" + definition.id() + "' persona=" + definition.persona() +
                (context.sandboxMode() ? " [sandbox]" : "");

        if (context.hasPlayer()) {
            ServerPlayerEntity player = context.player();
            player.sendMessage(Text.literal(message).formatted(Formatting.GOLD), false);
        }
        source.sendFeedback(() -> Text.literal(message).formatted(Formatting.GOLD), false);
        if (context.server() != null) {
            context.server().getPlayerManager().broadcast(Text.literal(message).formatted(Formatting.GOLD), false);
            String actor = context.hasPlayer() ? context.player().getName().getString() : "system";
            recordManifestation(definition.id(), context.persona(), context.sandboxMode(), actor, context.server().getOverworld().getTime());
        }
        // TODO: invoke actual manifestation logic once modules are implemented.
        return true;
    }

    public void applyLegacyPersonaWeights(Map<EncounterPersona, Double> weights) {
        legacyPersonaWeights.clear();
        legacyPersonaWeights.putAll(weights);
        Herobrine.LOGGER.info("[Echoes] Loaded {} legacy persona weight(s).", legacyPersonaWeights.size());
    }

    public Map<EncounterPersona, Double> personaWeights() {
        return Collections.unmodifiableMap(legacyPersonaWeights);
    }

    public void attachConfigService(ConfigService service) {
        this.configService = service;
    }

    public synchronized java.util.List<ManifestationRecord> recentManifestations(int limit) {
        return feed.stream().limit(limit).toList();
    }

    public synchronized java.util.List<AuditEntry> recentAuditLog(int limit) {
        return auditLog.stream().limit(limit).toList();
    }

    private synchronized void recordManifestation(Identifier moduleId, EncounterPersona persona, boolean sandbox, String actor, long gameTime) {
        feedSequence++;
        feed.addFirst(new ManifestationRecord(feedSequence, moduleId, persona, sandbox, actor, gameTime));
        while (feed.size() > 64) {
            feed.removeLast();
        }
    }

    private synchronized void recordAudit(String actor, String action) {
        auditLog.addFirst(new AuditEntry(System.currentTimeMillis(), actor, action));
        while (auditLog.size() > 16) {
            auditLog.removeLast();
        }
    }

    public record ManifestationRecord(long sequence, Identifier moduleId, EncounterPersona persona, boolean sandbox, String actor, long gameTime) {}

    public record AuditEntry(long timestamp, String actor, String action) {}
}
