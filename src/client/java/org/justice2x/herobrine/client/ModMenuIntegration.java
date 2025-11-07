package org.justice2x.herobrine.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.justice2x.herobrine.client.gui.EchoesSettingsScreen;

/**
 * Integrates Echoes with Mod Menu by exposing our accessibility screen as the mod config UI.
 */
public final class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            Screen previous = parent != null ? parent : MinecraftClient.getInstance().currentScreen;
            return new EchoesSettingsScreen(previous);
        };
    }
}
