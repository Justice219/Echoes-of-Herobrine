package org.justice2x.herobrine.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import org.justice2x.herobrine.client.gui.EchoesTestScreen;
import org.justice2x.herobrine.net.TestMenuRunPayload;
import org.justice2x.herobrine.net.TestMenuSyncPayload;

public final class TestMenuClientState {

    private static EchoesTestScreen currentScreen;

    private TestMenuClientState() {
    }

    public static void handle(TestMenuSyncPayload payload) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (payload.openScreen() || !(client.currentScreen instanceof EchoesTestScreen)) {
                currentScreen = new EchoesTestScreen(client.currentScreen, payload.scenarioIds());
                client.setScreen(currentScreen);
            } else if (currentScreen != null) {
                currentScreen.refresh(payload.scenarioIds());
            }
        });
    }

    public static void runScenario(String id) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getNetworkHandler() == null) {
            return;
        }
        ClientPlayNetworking.send(new TestMenuRunPayload(id));
    }
}
