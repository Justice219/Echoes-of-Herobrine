package org.justice2x.herobrine.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.client.PlayerSettingsClientState;
import org.justice2x.herobrine.player.PlayerSettingsService;

/**
 * Client-facing accessibility panel that lets players dial their scare intensity and audio comfort level.
 */
public class EchoesSettingsScreen extends Screen {

    private final Screen parent;
    private final boolean online;
    private double personalIntensity = PlayerSettingsClientState.personalIntensity();
    private boolean muteAudio = PlayerSettingsClientState.muteAudio();
    private ButtonWidget saveButton;

    public EchoesSettingsScreen(Screen parent) {
        super(Text.translatable("screen.echoes.settings.title"));
        this.parent = parent;
        MinecraftClient client = MinecraftClient.getInstance();
        this.online = client.player != null && client.getNetworkHandler() != null;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int startY = this.height / 4;

        TextWidget info = new TextWidget(centerX - 120, startY - 30, 240, 20,
                Text.translatable("screen.echoes.settings.global_hint", format(PlayerSettingsClientState.globalIntensity()))
                        .formatted(Formatting.GRAY),
                this.textRenderer);
        addDrawableChild(info);

        addDrawableChild(new IntensitySlider(centerX - 120, startY, 240, 20, personalIntensity));

        addDrawableChild(CyclingButtonWidget.<Boolean>builder(value -> value
                        ? Text.translatable("options.on")
                        : Text.translatable("options.off"))
                .values(Boolean.FALSE, Boolean.TRUE)
                .initially(muteAudio)
                .build(centerX - 120, startY + 40, 240, 20, Text.translatable("screen.echoes.settings.mute_audio"),
                        (button, value) -> muteAudio = value));

        saveButton = ButtonWidget.builder(Text.translatable("screen.echoes.settings.save"), button -> {
                    if (PlayerSettingsClientState.submit(personalIntensity, muteAudio)) {
                        close();
                    }
                })
                .dimensions(centerX - 120, startY + 80, 115, 20)
                .build();
        saveButton.active = online;
        addDrawableChild(saveButton);

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cancel"), button -> close())
                .dimensions(centerX + 5, startY + 80, 115, 20)
                .build());

        if (!online) {
            addDrawableChild(new TextWidget(centerX - 120, startY + 110, 240, 20,
                    Text.translatable("screen.echoes.settings.offline").formatted(Formatting.RED),
                    this.textRenderer));
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    private static String format(double value) {
        return String.format(java.util.Locale.US, "%.2f", value);
    }

    private class IntensitySlider extends SliderWidget {

        protected IntensitySlider(int x, int y, int width, int height, double current) {
            super(x, y, width, height, Text.empty(), normalizeIntensity(current));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.translatable("screen.echoes.settings.intensity", format(value())));
        }

        @Override
        protected void applyValue() {
            personalIntensity = value();
        }

        private double range() {
            return PlayerSettingsService.MAX_INTENSITY - PlayerSettingsService.MIN_INTENSITY;
        }

        private double value() {
            return PlayerSettingsService.MIN_INTENSITY + this.value * range();
        }
    }

    private static double normalizeIntensity(double current) {
        double min = PlayerSettingsService.MIN_INTENSITY;
        double max = PlayerSettingsService.MAX_INTENSITY;
        double clamped = Math.max(min, Math.min(max, current));
        return (clamped - min) / (max - min);
    }
}
