package org.justice2x.herobrine.net;

import com.google.gson.JsonObject;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.api.EchoesEvents;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Optional webhook broadcaster for streamers/tooling. Disabled unless endpoints exist in config.
 */
public final class WebhookBroadcaster {

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private WebhookBroadcaster() {
    }

    public static void init() {
        EchoesEvents.MANIFESTATION_COMPLETED.register(signal -> broadcast("manifestation.completed", manifestationPayload(signal)));
        EchoesEvents.SHRINE_TRIGGERED.register(signal -> broadcast("shrine.triggered", shrinePayload(signal)));
    }

    private static void broadcast(String type, JsonObject payload) {
        List<String> endpoints = Herobrine.configService().config().webhookEndpoints();
        if (endpoints.isEmpty()) {
            return;
        }
        JsonObject envelope = new JsonObject();
        envelope.addProperty("type", type);
        envelope.addProperty("timestamp", Instant.now().toString());
        envelope.add("payload", payload);
        String body = envelope.toString();
        endpoints.forEach(url -> send(url, body));
    }

    private static void send(String url, String body) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .orTimeout(5, TimeUnit.SECONDS)
                    .exceptionally(ex -> {
                        Herobrine.LOGGER.warn("[Echoes] Webhook {} failed: {}", url, ex.getMessage());
                        return null;
                    });
        } catch (IllegalArgumentException ex) {
            Herobrine.LOGGER.warn("[Echoes] Invalid webhook url '{}': {}", url, ex.getMessage());
        }
    }

    private static JsonObject manifestationPayload(EchoesEvents.ManifestationSignal signal) {
        JsonObject payload = new JsonObject();
        payload.addProperty("module", signal.moduleId().toString());
        payload.addProperty("persona", signal.persona().name().toLowerCase());
        payload.addProperty("phase", signal.phase().id());
        payload.addProperty("sandbox", signal.sandbox());
        payload.addProperty("actor", signal.source().getName());
        if (signal.player() != null) {
            payload.addProperty("player", signal.player().getName().getString());
            var worldKey = signal.player().getCommandSource().getWorld().getRegistryKey().getValue().toString();
            payload.addProperty("dimension", worldKey);
        }
        return payload;
    }

    private static JsonObject shrinePayload(EchoesEvents.ShrineSignal signal) {
        JsonObject payload = new JsonObject();
        payload.addProperty("ritual", signal.ritualId().toString());
        payload.addProperty("player", signal.player().getName().getString());
        payload.addProperty("dimension", signal.world().getRegistryKey().getValue().toString());
        payload.addProperty("x", signal.anchor().getX());
        payload.addProperty("y", signal.anchor().getY());
        payload.addProperty("z", signal.anchor().getZ());
        return payload;
    }
}
