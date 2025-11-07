package org.justice2x.herobrine.encounter;

import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.Herobrine;

import java.util.Collections;
import java.util.List;

/**
 * Ensures manifestations remain multiplayer-safe and synchronized (PRD §Shared Legends).
 */
public final class ManifestationReplicator {

    private ManifestationReplicator() {
    }

    public static void broadcast(EncounterDefinition definition, EncounterContext context) {
        if (context.server() == null) {
            return;
        }
        List<ServerPlayerEntity> targets = resolveTargets(definition, context);
        if (targets.isEmpty()) {
            return;
        }

        Text header = Text.translatable("text.echoes.manifestation.header", definition.title()).formatted(Formatting.DARK_PURPLE);
        Text body = Text.translatable("text.echoes.manifestation.body", definition.description()).formatted(Formatting.GRAY);
        List<SoundEvent> sounds = resolveSounds(definition);

        for (ServerPlayerEntity target : targets) {
            target.sendMessage(header, false);
            target.sendMessage(body, false);
            if (!Herobrine.playerSettings().muteAudio(target.getUuid())) {
                sounds.forEach(sound -> target.playSound(sound, 0.8f, 1.0f));
            }
        }
    }

    private static List<ServerPlayerEntity> resolveTargets(EncounterDefinition definition, EncounterContext context) {
        if (definition.tuning().sharedVision()) {
            return context.server().getPlayerManager().getPlayerList();
        }
        if (context.hasPlayer()) {
            return List.of(context.player());
        }
        return Collections.emptyList();
    }

    private static List<SoundEvent> resolveSounds(EncounterDefinition definition) {
        return definition.tuning().audioCues().stream()
                .map(id -> Registries.SOUND_EVENT.getOptional(RegistryKey.of(RegistryKeys.SOUND_EVENT, id))
                        .map(RegistryEntry::value)
                        .orElse(null))
                .filter(sound -> sound != null)
                .toList();
    }
}
