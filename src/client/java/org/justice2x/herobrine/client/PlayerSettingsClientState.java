package org.justice2x.herobrine.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.justice2x.herobrine.client.gui.EchoesSettingsScreen;
import org.justice2x.herobrine.net.PlayerSettingsSyncPayload;
import org.justice2x.herobrine.net.PlayerSettingsUpdatePayload;
import org.justice2x.herobrine.player.PlayerSettingsService;

/**
 * Client-side cache of player accessibility settings so GUI sliders can reflect server data instantly.
 */
public final class PlayerSettingsClientState {

    private static double globalIntensity = 1.0;
    private static double personalIntensity = 1.0;
    private static boolean muteAudio = false;

    private PlayerSettingsClientState() {
    }

    public static void handle(PlayerSettingsSyncPayload payload) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            globalIntensity = payload.globalIntensity();
            personalIntensity = clamp(payload.personalIntensity());
            muteAudio = payload.muteAudio();
            if (payload.openScreen()) {
                Screen screen = new EchoesSettingsScreen(client.currentScreen);
                client.setScreen(screen);
            }
        });
    }

    public static boolean submit(double intensity, boolean mute) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getNetworkHandler() == null) {
            return false;
        }
        personalIntensity = clamp(intensity);
        muteAudio = mute;
        ClientPlayNetworking.send(new PlayerSettingsUpdatePayload(personalIntensity, muteAudio));
        return true;
    }

    public static double globalIntensity() {
        return globalIntensity;
    }

    public static double personalIntensity() {
        return personalIntensity;
    }

    public static boolean muteAudio() {
        return muteAudio;
    }

    private static double clamp(double value) {
        return Math.max(PlayerSettingsService.MIN_INTENSITY, Math.min(PlayerSettingsService.MAX_INTENSITY, value));
    }
}
