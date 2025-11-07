package org.justice2x.herobrine.encounter;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.api.EchoesEvents;
import org.justice2x.herobrine.config.ConfigService;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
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
    private final Map<Identifier, Long> moduleCooldowns = new ConcurrentHashMap<>();
    private final Map<String, Identifier> aliasIndex = new ConcurrentHashMap<>();
    private long feedSequence = 0L;
    private ConfigService configService;
    private volatile boolean paused;
    private volatile EncounterPhase phase = EncounterPhase.SEEDING;

    public void reload(Map<Identifier, EncounterDefinition> newDefinitions) {
        definitions.clear();
        definitions.putAll(newDefinitions);
        moduleCooldowns.keySet().retainAll(newDefinitions.keySet());
        rebuildAliasIndex();
        if (definitions.isEmpty()) {
            Herobrine.LOGGER.warn("[Echoes] No encounter definitions found; director will idle until datapack reload.");
        } else {
            Herobrine.LOGGER.info("[Echoes] Loaded {} encounter definition(s).", definitions.size());
        }
    }

    public Set<Identifier> moduleIds() {
        return Collections.unmodifiableSet(definitions.keySet());
    }

    public Collection<EncounterDefinition> definitionsView() {
        return Collections.unmodifiableCollection(definitions.values());
    }

    public Optional<EncounterDefinition> definition(Identifier id) {
        return Optional.ofNullable(definitions.get(id));
    }

    public Optional<Identifier> moduleByKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        Identifier parsed = Identifier.tryParse(key);
        if (parsed != null && definitions.containsKey(parsed)) {
            return Optional.of(parsed);
        }
        return Optional.ofNullable(aliasIndex.get(key.toLowerCase(Locale.ROOT)));
    }

    public Set<String> aliases() {
        return Collections.unmodifiableSet(aliasIndex.keySet());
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

    public EncounterPhase phase() {
        return phase;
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

    public boolean setPhase(EncounterPhase nextPhase, String actor) {
        if (nextPhase == null || nextPhase == phase) {
            return false;
        }
        phase = nextPhase;
        recordAudit(actor, "setstate:" + nextPhase.id());
        Herobrine.LOGGER.info("[Echoes] Encounter director phase -> {} (by {}).", nextPhase.name(), actor);
        return true;
    }

    public boolean trigger(Identifier id, EncounterContext context) {
        long start = System.nanoTime();
        boolean executed = false;
        try {
            EncounterDefinition definition = definitions.get(id);
            if (definition == null) {
                return false;
            }
            if (context.server() == null) {
                return false;
            }
            EncounterPhase currentPhase = phase;
            if (!definition.supportsPhase(currentPhase)) {
                context.source().sendFeedback(() ->
                                Text.literal("[Echoes] '" + id + "' unavailable during " + currentPhase.displayName() + " phase.")
                                        .formatted(Formatting.YELLOW),
                        false);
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
            if (!definition.supportsPersona(context.persona())) {
                context.source().sendFeedback(() ->
                                Text.literal("[Echoes] Persona '" + context.persona().name().toLowerCase(Locale.ROOT) +
                                        "' cannot trigger " + id + ".").formatted(Formatting.YELLOW),
                        false);
                return false;
            }
            if (context.hasPlayer()) {
                double suspicion = Herobrine.suspicionTracker().getPlayerSuspicion(context.player().getUuid());
                if (!definition.meetsSuspicion(suspicion)) {
                    context.source().sendFeedback(() ->
                                    Text.literal("[Echoes] Player suspicion " + String.format(Locale.ROOT, "%.1f", suspicion) +
                                            " below requirement (" + definition.tuning().minSuspicion() + ") for " + id + ".")
                                            .formatted(Formatting.YELLOW),
                            false);
                    return false;
                }
            }
            long gameTime = context.server().getOverworld().getTime();
            if (definition.cooldownTicks() > 0) {
                long last = moduleCooldowns.getOrDefault(id, Long.MIN_VALUE);
                long elapsed = gameTime - last;
                if (last != Long.MIN_VALUE && elapsed < definition.cooldownTicks()) {
                    long remaining = definition.cooldownTicks() - elapsed;
                    context.source().sendFeedback(() ->
                                    Text.literal("[Echoes] '" + id + "' cooling down (" + remaining + " ticks left).")
                                            .formatted(Formatting.YELLOW),
                            false);
                    return false;
                }
            }
            moduleCooldowns.put(id, gameTime);
            ServerCommandSource source = context.source();
            String message = "[Echoes] Triggered '" + definition.id() + "' persona=" + definition.persona() +
                    (context.sandboxMode() ? " [sandbox]" : "");
            String actor = context.hasPlayer() && !context.silent()
                    ? context.player().getName().getString()
                    : "system";

            if (!context.silent()) {
                if (context.hasPlayer()) {
                    ServerPlayerEntity player = context.player();
                    player.sendMessage(Text.literal(message).formatted(Formatting.GOLD), false);
                }
                source.sendFeedback(() -> Text.literal(message).formatted(Formatting.GOLD), false);
                if (context.server() != null) {
                    context.server().getPlayerManager().broadcast(Text.literal(message).formatted(Formatting.GOLD), false);
                    recordManifestation(definition.id(), context.persona(), context.sandboxMode(), actor, gameTime);
                }
            } else if (context.server() != null) {
                recordManifestation(definition.id(), context.persona(), context.sandboxMode(), actor, gameTime);
            }
            EchoesEvents.ManifestationSignal signal = new EchoesEvents.ManifestationSignal(
                    definition.id(),
                    context.persona(),
                    currentPhase,
                    context.sandboxMode(),
                    context.source(),
                    context.player()
            );
            EchoesEvents.MANIFESTATION_STARTED.invoker().onManifestation(signal);
            ManifestationExecutor.run(definition, context);
            EchoesEvents.MANIFESTATION_COMPLETED.invoker().onManifestation(signal);
            executed = true;
            return true;
        } finally {
            Herobrine.telemetry().recordEncounter(id, System.nanoTime() - start, executed);
        }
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

    private synchronized void recordManifestation(Identifier moduleId, EncounterPersona persona, boolean sandbox, String actor, long gameTime) {
        feedSequence++;
        feed.addFirst(new ManifestationRecord(feedSequence, moduleId, persona, sandbox, actor, gameTime));
        while (feed.size() > 64) {
            feed.removeLast();
        }
    }

    private synchronized void recordAudit(String actor, String action) {
        Herobrine.auditLog().record(actor, action);
    }

    private void rebuildAliasIndex() {
        aliasIndex.clear();
        definitions.values().forEach(def -> {
            String alias = def.commandAlias();
            if (alias == null || alias.isBlank()) {
                return;
            }
            Identifier existing = aliasIndex.putIfAbsent(alias, def.id());
            if (existing != null && !existing.equals(def.id())) {
                Herobrine.LOGGER.warn("[Echoes] Duplicate alias '{}' between {} and {}; keeping first.", alias, existing, def.id());
            }
        });
    }

    public record ManifestationRecord(long sequence, Identifier moduleId, EncounterPersona persona, boolean sandbox, String actor, long gameTime) {}
}
