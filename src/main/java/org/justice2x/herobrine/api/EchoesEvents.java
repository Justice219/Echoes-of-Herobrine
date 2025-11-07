package org.justice2x.herobrine.api;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.justice2x.herobrine.encounter.EncounterPhase;
import org.justice2x.herobrine.encounter.EncounterPersona;

/**
 * Public Fabric events exposing Echoes' internal state for creators and compat layers.
 */
public final class EchoesEvents {

    private EchoesEvents() {
    }

    public static final Event<ManifestationListener> MANIFESTATION_STARTED = EventFactory.createArrayBacked(
            ManifestationListener.class,
            listeners -> signal -> {
                for (ManifestationListener listener : listeners) {
                    listener.onManifestation(signal);
                }
            }
    );

    public static final Event<ManifestationListener> MANIFESTATION_COMPLETED = EventFactory.createArrayBacked(
            ManifestationListener.class,
            listeners -> signal -> {
                for (ManifestationListener listener : listeners) {
                    listener.onManifestation(signal);
                }
            }
    );

    public static final Event<ShrineListener> SHRINE_TRIGGERED = EventFactory.createArrayBacked(
            ShrineListener.class,
            listeners -> signal -> {
                for (ShrineListener listener : listeners) {
                    listener.onShrine(signal);
                }
            }
    );

    @FunctionalInterface
    public interface ManifestationListener {
        void onManifestation(ManifestationSignal signal);
    }

    public record ManifestationSignal(Identifier moduleId,
                                      EncounterPersona persona,
                                      EncounterPhase phase,
                                      boolean sandbox,
                                      ServerCommandSource source,
                                      ServerPlayerEntity player) {
    }

    @FunctionalInterface
    public interface ShrineListener {
        void onShrine(ShrineSignal signal);
    }

    public record ShrineSignal(Identifier ritualId,
                               ServerPlayerEntity player,
                               ServerWorld world,
                               BlockPos anchor) {
    }
}
