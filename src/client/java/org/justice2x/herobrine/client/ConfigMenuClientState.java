package org.justice2x.herobrine.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.justice2x.herobrine.client.gui.EchoesAdminConfigScreen;
import org.justice2x.herobrine.net.ConfigMenuSyncPayload;
import org.justice2x.herobrine.net.ConfigUpdatePayload;

/**
 * Handles syncing the operator config screen with the server.
 */
public final class ConfigMenuClientState {

    private static EchoesAdminConfigScreen currentScreen;

    private ConfigMenuClientState() {
    }

    public static void handle(ConfigMenuSyncPayload payload) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (payload.openScreen() || !(client.currentScreen instanceof EchoesAdminConfigScreen screen)) {
                Screen parent = client.currentScreen;
                currentScreen = new EchoesAdminConfigScreen(parent, payload);
                client.setScreen(currentScreen);
            } else {
                currentScreen = screen;
                screen.refresh(payload);
            }
        });
    }

    public static void send(ConfigUpdatePayload payload) {
        ClientPlayNetworking.send(payload);
    }
}
